package dev.agentworkshq.os.core.service;

import dev.agentworkshq.os.core.entity.OrgMember;
import dev.agentworkshq.os.core.entity.User;
import dev.agentworkshq.os.core.repository.OrgMemberRepository;
import dev.agentworkshq.os.core.repository.UserRepository;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.ForbiddenException;
import dev.agentworkshq.os.shared.exception.UnauthorizedException;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * Reads the caller's membership from the database instead of trusting the session, so deactivating
 * or removing someone takes effect on their next request.
 */
@Component
class SessionCurrentUserContext implements CurrentUserContext {

    private static final String RESOLVED_ORG = SessionCurrentUserContext.class.getName() + ".orgId";

    /** The organization found for a user; {@code orgId} is {@code null} when there is none. */
    private record Resolved(Long userId, Long orgId) {}

    private final OrgMemberRepository orgMemberRepository;
    private final UserRepository userRepository;

    SessionCurrentUserContext(OrgMemberRepository orgMemberRepository, UserRepository userRepository) {
        this.orgMemberRepository = orgMemberRepository;
        this.userRepository = userRepository;
    }

    @Override
    public Long userId() {
        return principal().userId();
    }

    @Override
    public Long orgId() {
        return activeOrgId().orElseThrow(() -> new ForbiddenException(ErrorMessages.E029));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Long> activeOrgId() {
        Long userId = principal().userId();
        // The membership cannot change for the caller within one request, so it is read once.
        RequestAttributes request = RequestContextHolder.getRequestAttributes();
        if (request != null && request.getAttribute(RESOLVED_ORG, RequestAttributes.SCOPE_REQUEST)
                instanceof Resolved resolved && resolved.userId().equals(userId)) {
            return Optional.ofNullable(resolved.orgId());
        }
        Optional<Long> orgId = membership(userId).map(member -> member.getOrganization().getId());
        if (request != null) {
            request.setAttribute(RESOLVED_ORG, new Resolved(userId, orgId.orElse(null)),
                    RequestAttributes.SCOPE_REQUEST);
        }
        return orgId;
    }

    @Override
    @Transactional(readOnly = true)
    public Role role() {
        return membership(principal().userId())
                .map(OrgMember::getRole)
                .orElseThrow(() -> new ForbiddenException(ErrorMessages.E029));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isOrgMember(Long userId) {
        Long orgId = orgId();
        return orgMemberRepository.findByUserIdAndOrganizationId(userId, orgId)
                .filter(OrgMember::isActive)
                .map(OrgMember::getUser)
                .filter(User::isActive)
                .isPresent();
    }

    /** The active membership of an account that is itself active. */
    private Optional<OrgMember> membership(Long userId) {
        Optional<OrgMember> member = orgMemberRepository.findActiveByUserId(userId);
        boolean accountActive = member.isPresent()
                ? member.get().getUser().isActive()
                : userRepository.findById(userId).filter(User::isActive).isPresent();
        if (!accountActive) {
            throw new UnauthorizedException(ErrorMessages.E003);
        }
        return member;
    }

    private AuthenticatedUser principal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return user;
        }
        throw new UnauthorizedException(ErrorMessages.E003);
    }
}
