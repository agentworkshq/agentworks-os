package dev.agentworkshq.os.core.service;

import dev.agentworkshq.os.core.dto.MemberResponse;
import dev.agentworkshq.os.core.entity.OrgMember;
import dev.agentworkshq.os.core.entity.Organization;
import dev.agentworkshq.os.core.repository.OrgMemberRepository;
import dev.agentworkshq.os.core.repository.OrganizationRepository;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.ForbiddenException;
import dev.agentworkshq.os.shared.exception.ResourceNotFoundException;
import dev.agentworkshq.os.shared.exception.ServiceException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * How administrators change who is in the organization and what they may do. Each change locks the
 * organization first, so that two administrators cannot together leave it without an administrator.
 * Whoever is not in the caller's organization is reported as missing.
 */
@Service
public class MemberAdminService {

    private final OrgMemberRepository orgMemberRepository;
    private final OrganizationRepository organizationRepository;
    private final CurrentUserContext currentUser;
    private final ActivityLogger activityLogger;
    private final ApplicationEventPublisher events;

    MemberAdminService(OrgMemberRepository orgMemberRepository, OrganizationRepository organizationRepository,
                       CurrentUserContext currentUser, ActivityLogger activityLogger,
                       ApplicationEventPublisher events) {
        this.orgMemberRepository = orgMemberRepository;
        this.organizationRepository = organizationRepository;
        this.currentUser = currentUser;
        this.activityLogger = activityLogger;
        this.events = events;
    }

    /** The owner stays an administrator, and so does the last one. */
    @Transactional
    public MemberResponse changeRole(Long userId, Role role) {
        Context context = open(userId);
        OrgMember member = context.member();
        Role before = member.getRole();
        if (before != role) {
            if (role != Role.ADMIN) {
                requireNotOwner(context);
                if (member.isActive() && before == Role.ADMIN) {
                    requireAnotherAdmin(context);
                }
            }
            member.setRole(role);
            orgMemberRepository.flush();
            activityLogger.log(CoreActivityAction.MEMBER_ROLE_CHANGED,
                    "user " + userId + ", " + before + " to " + role);
        }
        return MemberMapper.toResponse(member);
    }

    /**
     * Switches the membership on or off. The account stays as it is, and so do the person's team
     * memberships. An inactive membership counts as no membership at all.
     */
    @Transactional
    public MemberResponse changeStatus(Long userId, boolean active) {
        Context context = open(userId);
        OrgMember member = context.member();
        if (member.isActive() != active) {
            if (active) {
                requireNoOtherOrganization(userId);
            } else {
                requireNotSelf(userId);
                requireNotOwner(context);
                if (member.getRole() == Role.ADMIN) {
                    requireAnotherAdmin(context);
                }
            }
            member.setActive(active);
            try {
                orgMemberRepository.flush();
            } catch (DataIntegrityViolationException e) {
                // Another request gave the person an active membership elsewhere in the meantime.
                throw new ServiceException(ErrorMessages.E030);
            }
            activityLogger.log(active ? CoreActivityAction.MEMBER_REACTIVATED : CoreActivityAction.MEMBER_DEACTIVATED,
                    "user " + userId);
        }
        return MemberMapper.toResponse(member);
    }

    /** Marks the membership as deleted. The person can be invited again later. */
    @Transactional
    public void remove(Long userId) {
        Context context = open(userId);
        OrgMember member = context.member();
        requireNotSelf(userId);
        requireNotOwner(context);
        if (member.isActive() && member.getRole() == Role.ADMIN) {
            requireAnotherAdmin(context);
        }
        member.setDeleted(true);
        orgMemberRepository.flush();
        activityLogger.log(CoreActivityAction.MEMBER_REMOVED, "user " + userId);
        events.publishEvent(new MemberRemoved(context.organization().getId(), userId));
    }

    private record Context(Organization organization, OrgMember member) {}

    private Context open(Long userId) {
        if (currentUser.role() != Role.ADMIN) {
            throw new ForbiddenException(ErrorMessages.E004);
        }
        Long orgId = currentUser.orgId();
        Organization organization = organizationRepository.lockById(orgId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E014));
        OrgMember member = orgMemberRepository.findByUserIdAndOrganizationId(userId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E014));
        return new Context(organization, member);
    }

    private void requireNotSelf(Long userId) {
        if (userId.equals(currentUser.userId())) {
            throw new ServiceException(ErrorMessages.E033);
        }
    }

    private static void requireNotOwner(Context context) {
        if (context.organization().getOwner().getId().equals(context.member().getUser().getId())) {
            throw new ServiceException(ErrorMessages.E032);
        }
    }

    private void requireAnotherAdmin(Context context) {
        if (!orgMemberRepository.existsOtherActiveAdmin(context.organization().getId(),
                context.member().getUser().getId())) {
            throw new ServiceException(ErrorMessages.E031);
        }
    }

    private void requireNoOtherOrganization(Long userId) {
        if (orgMemberRepository.findActiveByUserId(userId).isPresent()) {
            throw new ServiceException(ErrorMessages.E030);
        }
    }
}
