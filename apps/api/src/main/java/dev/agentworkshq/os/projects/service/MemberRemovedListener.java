package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.MemberRemoved;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Takes someone who was removed from the organization off its teams, also as their lead. Deactivated
 * people stay on them.
 */
@Component
class MemberRemovedListener {

    private final TeamMemberService teamMemberService;

    MemberRemovedListener(TeamMemberService teamMemberService) {
        this.teamMemberService = teamMemberService;
    }

    // Runs inside the removing transaction: a failure here undoes the removal.
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void onMemberRemoved(MemberRemoved event) {
        teamMemberService.removeFromAllTeams(event.orgId(), event.userId());
    }
}
