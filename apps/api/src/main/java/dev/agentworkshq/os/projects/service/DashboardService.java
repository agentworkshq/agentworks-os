package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.CurrentUserContext;
import dev.agentworkshq.os.core.service.OrgStats;
import dev.agentworkshq.os.projects.dto.DashboardSummaryResponse;
import dev.agentworkshq.os.projects.repository.ProductRepository;
import dev.agentworkshq.os.projects.repository.TaskRepository;
import dev.agentworkshq.os.projects.repository.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    private final ProductRepository productRepository;
    private final TeamRepository teamRepository;
    private final TaskRepository taskRepository;
    private final OrgStats orgStats;
    private final CurrentUserContext currentUser;

    DashboardService(ProductRepository productRepository, TeamRepository teamRepository,
                     TaskRepository taskRepository, OrgStats orgStats, CurrentUserContext currentUser) {
        this.productRepository = productRepository;
        this.teamRepository = teamRepository;
        this.taskRepository = taskRepository;
        this.orgStats = orgStats;
        this.currentUser = currentUser;
    }

    /** Every member of the organization may read it. */
    @Transactional(readOnly = true)
    public DashboardSummaryResponse summary() {
        Long orgId = currentUser.orgId();
        return new DashboardSummaryResponse(productRepository.countByOrgId(orgId),
                teamRepository.countByProductOrgId(orgId), orgStats.activeMembers(orgId),
                orgStats.pendingInvites(orgId), taskRepository.countOpen(orgId),
                taskRepository.countOverdue(orgId, TaskMapper.today()),
                taskRepository.countOpenAssignedTo(orgId, currentUser.userId()));
    }
}
