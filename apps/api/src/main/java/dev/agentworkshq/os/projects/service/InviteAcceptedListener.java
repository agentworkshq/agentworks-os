package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.InviteAccepted;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Puts someone who joined through an invite on the team named in it. */
@Component
class InviteAcceptedListener {

    private final TeamMemberService teamMemberService;

    InviteAcceptedListener(TeamMemberService teamMemberService) {
        this.teamMemberService = teamMemberService;
    }

    // Runs after the commit, so the membership of the organization is stored. A failure here is logged
    // by the framework and leaves the accepted invite in place.
    @TransactionalEventListener
    void onInviteAccepted(InviteAccepted event) {
        if (event.teamId() != null) {
            teamMemberService.addInvited(event.orgId(), event.teamId(), event.userId());
        }
    }
}
