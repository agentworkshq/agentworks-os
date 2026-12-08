package dev.agentworkshq.os.core.service;

import dev.agentworkshq.os.core.dto.AcceptInviteRequest;
import dev.agentworkshq.os.core.dto.InviteInfoResponse;
import dev.agentworkshq.os.core.dto.MeResponse;
import dev.agentworkshq.os.core.entity.Invite;
import dev.agentworkshq.os.core.entity.OrgMember;
import dev.agentworkshq.os.core.entity.Organization;
import dev.agentworkshq.os.core.entity.User;
import dev.agentworkshq.os.core.repository.InviteRepository;
import dev.agentworkshq.os.core.repository.OrgMemberRepository;
import dev.agentworkshq.os.core.repository.OrganizationRepository;
import dev.agentworkshq.os.core.repository.UserRepository;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.ForbiddenException;
import dev.agentworkshq.os.shared.exception.ResourceAlreadyExistException;
import dev.agentworkshq.os.shared.exception.ResourceNotFoundException;
import dev.agentworkshq.os.shared.exception.ServiceException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What the holder of an invite link can do. A token that is unknown, expired, revoked or already used
 * always gives the same error, so the answer says nothing about which of these it is.
 */
@Service
public class InviteAcceptanceService {

    /**
     * The outcome of accepting.
     *
     * @param profile    the user in the organization they joined
     * @param newSession whom to log in, or {@code null} if the user is logged in already
     */
    public record Acceptance(MeResponse profile, AuthenticatedUser newSession) {}

    private final InviteRepository inviteRepository;
    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final OrgMemberRepository orgMemberRepository;
    private final SignupService signupService;
    private final ActivityLogService activityLog;
    private final ApplicationEventPublisher events;

    InviteAcceptanceService(InviteRepository inviteRepository, UserRepository userRepository,
                            OrganizationRepository organizationRepository,
                            OrgMemberRepository orgMemberRepository, SignupService signupService,
                            ActivityLogService activityLog, ApplicationEventPublisher events) {
        this.inviteRepository = inviteRepository;
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.orgMemberRepository = orgMemberRepository;
        this.signupService = signupService;
        this.activityLog = activityLog;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public InviteInfoResponse info(String token) {
        Invite invite = usable(inviteRepository.findByTokenHash(InviteTokens.hash(token)));
        Organization organization = organization(invite);
        return new InviteInfoResponse(invite.getEmail(), organization.getName(), invite.getRole(),
                userRepository.isEmailTaken(invite.getEmail()),
                orgMemberRepository.hasActiveMembership(invite.getEmail()));
    }

    /**
     * Makes the invited person a member. Someone without an account gets one from the name and
     * password. Someone with an account must be logged in to it.
     *
     * @param loggedInUserId the caller, or {@code null} if nobody is logged in
     */
    @Transactional
    public Acceptance accept(AcceptInviteRequest request, Long loggedInUserId) {
        // The lock lets only one of several simultaneous requests use the invite.
        Invite invite = usable(inviteRepository.lockByTokenHash(InviteTokens.hash(request.token())));
        Organization organization = organization(invite);

        boolean newAccount = !userRepository.isEmailTaken(invite.getEmail());
        User user = newAccount ? createUser(request, invite) : invitedUser(invite, loggedInUserId);
        OrgMember member = join(organization, user, invite.getRole());

        invite.setStatus(InviteStatus.ACCEPTED);
        invite.setAcceptedAt(Instant.now().truncatedTo(ChronoUnit.MICROS));
        activityLog.record(user.getId(), organization.getId(), CoreActivityAction.INVITE_ACCEPTED,
                String.valueOf(invite.getId()));
        events.publishEvent(new InviteAccepted(organization.getId(), user.getId(), invite.getTeamId()));

        return new Acceptance(ProfileMapper.toMeResponse(member),
                newAccount ? new AuthenticatedUser(user.getId(), user.getPasswordVersion()) : null);
    }

    private static Invite usable(Optional<Invite> found) {
        return found.filter(invite -> invite.statusAt(Instant.now()) == InviteStatus.PENDING)
                .orElseThrow(InviteAcceptanceService::unusableInvite);
    }

    private Organization organization(Invite invite) {
        return organizationRepository.findById(invite.getOrgId())
                .orElseThrow(InviteAcceptanceService::unusableInvite);
    }

    /** The invite reached the address, which proves that it belongs to the new user. */
    private User createUser(AcceptInviteRequest request, Invite invite) {
        if (isMissing(request.name()) || isMissing(request.password())) {
            throw new ServiceException(ErrorMessages.E027);
        }
        return signupService.createUser(request.name(), invite.getEmail(), request.password());
    }

    private User invitedUser(Invite invite, Long loggedInUserId) {
        return Optional.ofNullable(loggedInUserId)
                .flatMap(userRepository::findById)
                .filter(user -> user.isActive() && user.getEmail().equals(invite.getEmail()))
                .orElseThrow(() -> new ForbiddenException(ErrorMessages.E026));
    }

    /**
     * Someone who was removed or deactivated earlier gets the old membership back, with the invited
     * role. A person belongs to one organization at a time.
     */
    private OrgMember join(Organization organization, User user, Role role) {
        Optional<OrgMember> earlier = orgMemberRepository.findIncludingRemoved(organization.getId(), user.getId());
        if (earlier.filter(member -> member.isActive() && !member.isDeleted()).isPresent()) {
            throw new ResourceAlreadyExistException(ErrorMessages.E020);
        }
        OrgMember member = earlier.orElseGet(() -> {
            OrgMember created = new OrgMember();
            created.setOrganization(organization);
            created.setUser(user);
            return created;
        });
        if (orgMemberRepository.findActiveByUserId(user.getId()).isPresent()) {
            throw new ResourceAlreadyExistException(ErrorMessages.E030);
        }
        member.setRole(role);
        member.setDeleted(false);
        member.setActive(true);
        try {
            return orgMemberRepository.saveAndFlush(member);
        } catch (DataIntegrityViolationException e) {
            // Another request gave the same person an active membership in the meantime.
            throw new ResourceAlreadyExistException(ErrorMessages.E030);
        }
    }

    private static boolean isMissing(String text) {
        return text == null || text.isBlank();
    }

    private static ResourceNotFoundException unusableInvite() {
        return new ResourceNotFoundException(ErrorMessages.E022);
    }
}
