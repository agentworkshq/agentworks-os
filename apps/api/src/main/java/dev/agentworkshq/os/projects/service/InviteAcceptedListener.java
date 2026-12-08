package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.InviteAccepted;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Puts someone who joined through an invite on the team named in it. */
@Slf4j
@Component
class InviteAcceptedListener {

    private final TeamMemberService teamMemberService;

    InviteAcceptedListener(TeamMemberService teamMemberService) {
        this.teamMemberService = teamMemberService;
    }

    // Runs after the commit, so the membership of the organization is stored. A failure here leaves the
    // accepted invite in place.
    @TransactionalEventListener
    void onInviteAccepted(InviteAccepted event) {
        if (event.teamId() == null) {
            return;
        }
        try {
            teamMemberService.addInvited(event.orgId(), event.teamId(), event.userId());
        } catch (RuntimeException e) {
            // Only ids and the type: database errors can quote stored values.
            log.warn("User {} of organization {} could not be added to team {}: {}", event.userId(),
                    event.orgId(), event.teamId(), e.getClass().getSimpleName());
        }
    }
}
