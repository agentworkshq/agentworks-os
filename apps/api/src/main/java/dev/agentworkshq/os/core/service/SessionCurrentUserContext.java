package dev.agentworkshq.os.core.service;

import dev.agentworkshq.os.core.entity.OrgMember;
import dev.agentworkshq.os.core.entity.User;
import dev.agentworkshq.os.core.repository.OrgMemberRepository;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.UnauthorizedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class SessionCurrentUserContext implements CurrentUserContext {

    private final OrgMemberRepository orgMemberRepository;

    SessionCurrentUserContext(OrgMemberRepository orgMemberRepository) {
        this.orgMemberRepository = orgMemberRepository;
    }

    @Override
    public Long userId() {
        return principal().userId();
    }

    @Override
    public Long orgId() {
        return principal().orgId();
    }

    @Override
    @Transactional(readOnly = true)
    public Role role() {
        AuthenticatedUser user = principal();
        return orgMemberRepository.findByUserIdAndOrganizationId(user.userId(), user.orgId())
                .map(OrgMember::getRole)
                .orElseThrow(() -> new UnauthorizedException(ErrorMessages.E003));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isOrgMember(Long userId) {
        return orgMemberRepository.findByUserIdAndOrganizationId(userId, principal().orgId())
                .map(OrgMember::getUser)
                .filter(User::isActive)
                .isPresent();
    }

    private AuthenticatedUser principal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return user;
        }
        throw new UnauthorizedException(ErrorMessages.E003);
    }
}
