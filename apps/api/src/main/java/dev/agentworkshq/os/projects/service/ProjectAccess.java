package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.CurrentUserContext;
import dev.agentworkshq.os.core.service.Role;
import dev.agentworkshq.os.projects.entity.Team;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.ForbiddenException;
import dev.agentworkshq.os.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Component;

/**
 * Who may change what. Callers look the resource up inside their organization before asking, so that
 * another organization's data is reported as missing and never as forbidden.
 */
@Component
class ProjectAccess {

    private final CurrentUserContext currentUser;

    ProjectAccess(CurrentUserContext currentUser) {
        this.currentUser = currentUser;
    }

    /** Only administrators create, change or delete products and teams. */
    void requireAdmin() {
        if (currentUser.role() != Role.ADMIN) {
            throw new ForbiddenException(ErrorMessages.E004);
        }
    }

    /** Administrators manage the members of every team, leads only those of teams they lead. */
    void requireMemberManager(Team team) {
        Role role = currentUser.role();
        boolean leadsTeam = role == Role.LEAD && currentUser.userId().equals(team.getLeadUserId());
        if (role != Role.ADMIN && !leadsTeam) {
            throw new ForbiddenException(ErrorMessages.E004);
        }
    }

    /** Only people of the caller's organization can be put on a team or made its lead. */
    void requireOrgMember(Long userId) {
        if (!currentUser.isOrgMember(userId)) {
            throw new ResourceNotFoundException(ErrorMessages.E014);
        }
    }
}
