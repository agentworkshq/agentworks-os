package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.CurrentUserContext;
import dev.agentworkshq.os.core.service.OrgStats;
import dev.agentworkshq.os.projects.dto.DashboardSummaryResponse;
import dev.agentworkshq.os.projects.dto.GoalProgress;
import dev.agentworkshq.os.projects.entity.GoalHealth;
import dev.agentworkshq.os.projects.entity.GoalStatus;
import dev.agentworkshq.os.projects.repository.ActiveGoalFigures;
import dev.agentworkshq.os.projects.repository.GoalRepository;
import dev.agentworkshq.os.projects.repository.ProductRepository;
import dev.agentworkshq.os.projects.repository.TaskRepository;
import dev.agentworkshq.os.projects.repository.TeamRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    private final ProductRepository productRepository;
    private final TeamRepository teamRepository;
    private final TaskRepository taskRepository;
    private final GoalRepository goalRepository;
    private final OrgStats orgStats;
    private final CurrentUserContext currentUser;

    DashboardService(ProductRepository productRepository, TeamRepository teamRepository,
                     TaskRepository taskRepository, GoalRepository goalRepository, OrgStats orgStats,
                     CurrentUserContext currentUser) {
        this.productRepository = productRepository;
        this.teamRepository = teamRepository;
        this.taskRepository = taskRepository;
        this.goalRepository = goalRepository;
        this.orgStats = orgStats;
        this.currentUser = currentUser;
    }

    /** Every member of the organization may read it. */
    @Transactional(readOnly = true)
    public DashboardSummaryResponse summary() {
        Long orgId = currentUser.orgId();
        LocalDate today = TaskMapper.today();
        // One counting query for all active goals. Their health comes from the same rules as everywhere.
        List<ActiveGoalFigures> goals = goalRepository.activeGoalFigures(orgId, today);
        long atRisk = goals.stream().filter(goal -> GoalHealthCalculator.of(GoalStatus.ACTIVE, goal.startDate(),
                goal.dueDate(), GoalProgress.of(goal.total(), goal.done(), goal.inProgress(), goal.overdue()),
                today) == GoalHealth.AT_RISK).count();
        return new DashboardSummaryResponse(productRepository.countByOrgId(orgId),
                teamRepository.countByProductOrgId(orgId), orgStats.activeMembers(orgId),
                orgStats.pendingInvites(orgId), taskRepository.countOpen(orgId),
                taskRepository.countOverdue(orgId, today),
                taskRepository.countOpenAssignedTo(orgId, currentUser.userId()), goals.size(), atRisk);
    }
}
