package dev.agentworkshq.os.core.service;

import dev.agentworkshq.os.core.RateLimit;
import dev.agentworkshq.os.core.RateLimiter;
import dev.agentworkshq.os.core.dto.CreateInviteRequest;
import dev.agentworkshq.os.core.dto.InviteResponse;
import dev.agentworkshq.os.core.entity.Invite;
import dev.agentworkshq.os.core.entity.Organization;
import dev.agentworkshq.os.core.repository.InviteRepository;
import dev.agentworkshq.os.core.repository.OrgMemberRepository;
import dev.agentworkshq.os.core.repository.OrganizationRepository;
import dev.agentworkshq.os.projects.service.TeamLookup;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.AppException;
import dev.agentworkshq.os.shared.exception.ForbiddenException;
import dev.agentworkshq.os.shared.exception.ResourceAlreadyExistException;
import dev.agentworkshq.os.shared.exception.ResourceNotFoundException;
import dev.agentworkshq.os.shared.exception.ServiceException;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * How administrators manage the invites of their organization. Sending and resending are not
 * transactional as a whole: the invite is committed first and the mail is sent afterwards, so a mail
 * problem never undoes the invite and no link goes out for an invite that was not saved.
 */
@Service
@EnableConfigurationProperties(InviteProperties.class)
public class InviteService {

    /** An invite together with the outcome of its mail. */
    public record Delivery(InviteResponse invite, boolean emailSent) {}

    private record Issued(InviteResponse invite, InviteMailer.InviteMail mail) {}

    private final InviteRepository inviteRepository;
    private final OrgMemberRepository orgMemberRepository;
    private final OrganizationRepository organizationRepository;
    private final TeamLookup teamLookup;
    private final CurrentUserContext currentUser;
    private final ActivityLogger activityLogger;
    private final InviteMailer mailer;
    private final InviteProperties properties;
    private final TransactionTemplate transaction;
    private final RateLimiter rateLimiter;

    InviteService(InviteRepository inviteRepository, OrgMemberRepository orgMemberRepository,
                  OrganizationRepository organizationRepository, TeamLookup teamLookup,
                  CurrentUserContext currentUser, ActivityLogger activityLogger, InviteMailer mailer,
                  InviteProperties properties, PlatformTransactionManager transactionManager,
                  RateLimiter rateLimiter) {
        this.inviteRepository = inviteRepository;
        this.orgMemberRepository = orgMemberRepository;
        this.organizationRepository = organizationRepository;
        this.teamLookup = teamLookup;
        this.currentUser = currentUser;
        this.activityLogger = activityLogger;
        this.mailer = mailer;
        this.properties = properties;
        this.rateLimiter = rateLimiter;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public Delivery create(CreateInviteRequest request) {
        return deliver(transaction.execute(status -> saveNew(request)));
    }

    /** Replaces the token, so the earlier link stops working, and starts the expiry time again. */
    public Delivery resend(Long id) {
        return deliver(transaction.execute(status -> renew(id)));
    }

    /** Newest first. */
    @Transactional(readOnly = true)
    public Page<InviteResponse> list(Pageable pageable) {
        requireAdmin();
        Instant now = now();
        return inviteRepository.findByOrgId(currentUser.orgId(), pageable)
                .map(invite -> toResponse(invite, now));
    }

    @Transactional
    public void revoke(Long id) {
        requireAdmin();
        Invite invite = find(id);
        if (invite.statusAt(now()) != InviteStatus.PENDING) {
            throw new ServiceException(ErrorMessages.E025);
        }
        invite.setStatus(InviteStatus.REVOKED);
        log(CoreActivityAction.INVITE_REVOKED, invite);
    }

    private Issued saveNew(CreateInviteRequest request) {
        requireAdmin();
        Long orgId = currentUser.orgId();
        String email = EmailAddresses.normalize(request.email());
        requireNotMember(orgId, email);
        Instant now = now();
        inviteRepository.findByOrgIdAndEmailAndStatus(orgId, email, InviteStatus.PENDING).ifPresent(earlier -> {
            if (earlier.statusAt(now) == InviteStatus.PENDING) {
                throw new ResourceAlreadyExistException(ErrorMessages.E021);
            }
            // Stored now, so that it no longer counts as pending when the new invite is inserted.
            earlier.setStatus(InviteStatus.EXPIRED);
            inviteRepository.flush();
        });
        if (request.teamId() != null && !teamLookup.existsInOrg(request.teamId(), orgId)) {
            throw new ResourceNotFoundException(ErrorMessages.E013);
        }

        Invite invite = new Invite();
        invite.setOrgId(orgId);
        invite.setEmail(email);
        invite.setRole(request.role());
        invite.setTeamId(request.teamId());
        invite.setInvitedBy(currentUser.userId());
        String token = issueToken(invite, now);
        try {
            inviteRepository.saveAndFlush(invite);
        } catch (DataIntegrityViolationException e) {
            // Another request invited the address between the check and the insert.
            throw new ResourceAlreadyExistException(ErrorMessages.E021);
        }
        log(CoreActivityAction.INVITE_SENT, invite);
        return issued(invite, token, now);
    }

    private Issued renew(Long id) {
        requireAdmin();
        Invite invite = find(id);
        if (invite.getStatus() != InviteStatus.PENDING && invite.getStatus() != InviteStatus.EXPIRED) {
            throw new ServiceException(ErrorMessages.E024);
        }
        requireNotMember(invite.getOrgId(), invite.getEmail());
        // An expired invite may have been followed by a newer one for the same address.
        inviteRepository
                .findByOrgIdAndEmailAndStatus(invite.getOrgId(), invite.getEmail(), InviteStatus.PENDING)
                .filter(other -> !other.equals(invite))
                .ifPresent(other -> {
                    throw new ResourceAlreadyExistException(ErrorMessages.E021);
                });
        // Checked last and only for an invite of the caller's organization, so that refused requests
        // do not start the pause. The creation time keeps invites apart that were given the same id.
        if (!rateLimiter.tryAcquire(RateLimit.INVITE_RESEND_COOLDOWN,
                "invite " + invite.getId() + " " + invite.getCreatedOn())) {
            throw new AppException(ErrorMessages.E028);
        }
        Instant now = now();
        String token = issueToken(invite, now);
        try {
            inviteRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new ResourceAlreadyExistException(ErrorMessages.E021);
        }
        log(CoreActivityAction.INVITE_RESENT, invite);
        return issued(invite, token, now);
    }

    /** Opens the invite with a fresh token and returns that token. Only its hash is kept. */
    private String issueToken(Invite invite, Instant now) {
        String token = InviteTokens.newToken();
        invite.setTokenHash(InviteTokens.hash(token));
        invite.setStatus(InviteStatus.PENDING);
        invite.setExpiresAt(now.plus(Duration.ofDays(properties.expiryDays())));
        return token;
    }

    private Issued issued(Invite invite, String token, Instant now) {
        String orgName = organizationRepository.findById(invite.getOrgId())
                .map(Organization::getName)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E001));
        return new Issued(toResponse(invite, now), new InviteMailer.InviteMail(invite.getId(),
                invite.getEmail(), orgName, invite.getRole(), token, invite.getExpiresAt()));
    }

    private Delivery deliver(Issued issued) {
        return new Delivery(issued.invite(), mailer.send(issued.mail()));
    }

    private void requireAdmin() {
        if (currentUser.role() != Role.ADMIN) {
            throw new ForbiddenException(ErrorMessages.E004);
        }
    }

    private void requireNotMember(Long orgId, String email) {
        if (orgMemberRepository.isActiveMember(orgId, email)) {
            throw new ResourceAlreadyExistException(ErrorMessages.E020);
        }
    }

    /** An invite of another organization is reported as missing. */
    private Invite find(Long id) {
        return inviteRepository.lockByIdAndOrgId(id, currentUser.orgId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E023));
    }

    private void log(CoreActivityAction action, Invite invite) {
        activityLogger.log(action, String.valueOf(invite.getId()));
    }

    private static InviteResponse toResponse(Invite invite, Instant now) {
        return new InviteResponse(invite.getId(), invite.getEmail(), invite.getRole(), invite.getTeamId(),
                invite.statusAt(now), invite.getInvitedBy(), invite.getExpiresAt(), invite.getAcceptedAt(),
                invite.getCreatedOn());
    }

    // The database keeps microseconds, so the value in a response matches the stored one.
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
