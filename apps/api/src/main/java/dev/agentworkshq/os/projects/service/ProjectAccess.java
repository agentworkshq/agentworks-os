package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.CurrentUserContext;
import dev.agentworkshq.os.core.service.Role;
import dev.agentworkshq.os.projects.entity.Task;
import dev.agentworkshq.os.projects.entity.TaskComment;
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

    /** Administrators and leads manage every task of the organization. */
    boolean managesAllTasks() {
        return currentUser.role() != Role.MEMBER;
    }

    /** Ordinary members may change only the tasks assigned to them or reported by them. */
    void requireTaskEditor(Task task) {
        if (managesAllTasks()) {
            return;
        }
        Long me = currentUser.userId();
        if (!me.equals(task.getAssigneeUserId()) && !me.equals(task.getReporterUserId())) {
            throw new ForbiddenException(ErrorMessages.E004);
        }
    }

    /** Only administrators and leads create, change, delete and close goals. Members only read them. */
    void requireGoalManager() {
        if (currentUser.role() == Role.MEMBER) {
            throw new ForbiddenException(ErrorMessages.E004);
        }
    }

    /** Only administrators and leads delete tasks. */
    void requireTaskManager() {
        if (!managesAllTasks()) {
            throw new ForbiddenException(ErrorMessages.E004);
        }
    }

    /**
     * Ordinary members may take a task for themselves or give up their own, nothing else.
     *
     * @param newAssignee the person the task is given to, or {@code null} to leave it unassigned
     * @param currentAssignee the person who has it now, or {@code null}
     */
    void requireMayAssign(Long newAssignee, Long currentAssignee) {
        if (managesAllTasks() || (newAssignee == null && currentAssignee == null)) {
            return;
        }
        Long me = currentUser.userId();
        boolean takesIt = me.equals(newAssignee);
        boolean givesItUp = newAssignee == null && me.equals(currentAssignee);
        if (!takesIt && !givesItUp) {
            throw new ForbiddenException(ErrorMessages.E004);
        }
    }

    /** Only the author changes the text of a comment, administrators included. */
    void requireCommentAuthor(TaskComment comment) {
        if (!currentUser.userId().equals(comment.getAuthorUserId())) {
            throw new ForbiddenException(ErrorMessages.E004);
        }
    }

    /** The author removes their own comment, and administrators any comment. */
    void requireCommentRemover(TaskComment comment) {
        if (currentUser.role() != Role.ADMIN && !currentUser.userId().equals(comment.getAuthorUserId())) {
            throw new ForbiddenException(ErrorMessages.E004);
        }
    }
}
