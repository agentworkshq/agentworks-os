package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.MemberRemoved;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Takes someone who was removed from the organization off its teams. Deactivated people stay on them. */
@Component
class MemberRemovedListener {

    private final TeamMemberService teamMemberService;

    MemberRemovedListener(TeamMemberService teamMemberService) {
        this.teamMemberService = teamMemberService;
    }

    // Runs after the commit, so the removal is stored. A failure here is logged by the framework and
    // leaves the removal in place.
    @TransactionalEventListener
    void onMemberRemoved(MemberRemoved event) {
        teamMemberService.removeFromAllTeams(event.orgId(), event.userId());
    }
}
