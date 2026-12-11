package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.MemberDirectory;
import dev.agentworkshq.os.projects.dto.TaskResponse;
import dev.agentworkshq.os.projects.entity.Goal;
import dev.agentworkshq.os.projects.entity.Product;
import dev.agentworkshq.os.projects.entity.Task;
import dev.agentworkshq.os.projects.entity.TaskStatus;
import dev.agentworkshq.os.projects.entity.Team;
import dev.agentworkshq.os.projects.repository.GoalRepository;
import dev.agentworkshq.os.projects.repository.ProductRepository;
import dev.agentworkshq.os.projects.repository.TeamRepository;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Turns tasks into responses. Names of people, products, teams and goals are read in one query each for the
 * whole list, however many tasks it has.
 */
@Component
class TaskMapper {

    private final MemberDirectory memberDirectory;
    private final ProductRepository productRepository;
    private final TeamRepository teamRepository;
    private final GoalRepository goalRepository;

    TaskMapper(MemberDirectory memberDirectory, ProductRepository productRepository,
               TeamRepository teamRepository, GoalRepository goalRepository) {
        this.memberDirectory = memberDirectory;
        this.productRepository = productRepository;
        this.teamRepository = teamRepository;
        this.goalRepository = goalRepository;
    }

    TaskResponse toResponse(Task task) {
        return toResponses(List.of(task)).get(0);
    }

    List<TaskResponse> toResponses(List<Task> tasks) {
        if (tasks.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = new HashSet<>();
        Set<Long> productIds = new HashSet<>();
        Set<Long> teamIds = new HashSet<>();
        Set<Long> goalIds = new HashSet<>();
        for (Task task : tasks) {
            if (task.getGoalId() != null) {
                goalIds.add(task.getGoalId());
            }
            userIds.add(task.getReporterUserId());
            if (task.getAssigneeUserId() != null) {
                userIds.add(task.getAssigneeUserId());
            }
            // Reading only the id of the product does not load it.
            productIds.add(task.getProduct().getId());
            if (task.getTeamId() != null) {
                teamIds.add(task.getTeamId());
            }
        }
        Map<Long, MemberDirectory.Member> members = memberDirectory.members(userIds);
        Map<Long, Product> products = productRepository.findAllById(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        // A deleted team is not found, so its tasks show no team.
        Map<Long, Team> teams = teamIds.isEmpty() ? Map.of() : teamRepository.findAllById(teamIds).stream()
                .collect(Collectors.toMap(Team::getId, Function.identity()));
        // A deleted goal is not found. Its tasks were unlinked anyway, so this only guards against a stale id.
        Map<Long, Goal> goals = goalIds.isEmpty() ? Map.of() : goalRepository.findAllById(goalIds).stream()
                .collect(Collectors.toMap(Goal::getId, Function.identity()));
        LocalDate today = today();
        return tasks.stream().map(task -> toResponse(task, members, products, teams, goals, today)).toList();
    }

    static LocalDate today() {
        return LocalDate.now(ZoneOffset.UTC);
    }

    private static TaskResponse toResponse(Task task, Map<Long, MemberDirectory.Member> members,
                                           Map<Long, Product> products, Map<Long, Team> teams,
                                           Map<Long, Goal> goals, LocalDate today) {
        TaskResponse.Assignee assignee = null;
        if (task.getAssigneeUserId() != null) {
            MemberDirectory.Member member = members.get(task.getAssigneeUserId());
            assignee = new TaskResponse.Assignee(task.getAssigneeUserId(),
                    member == null ? null : member.name(), member != null && member.active());
        }
        MemberDirectory.Member reporter = members.get(task.getReporterUserId());
        Product product = products.get(task.getProduct().getId());
        Team team = task.getTeamId() == null ? null : teams.get(task.getTeamId());
        Goal goal = task.getGoalId() == null ? null : goals.get(task.getGoalId());
        boolean overdue = task.getDueDate() != null && task.getDueDate().isBefore(today)
                && task.getStatus() != TaskStatus.DONE;
        return new TaskResponse(task.getId(), task.getTitle(), task.getDescription(), task.getStatus(),
                task.getPriority(), assignee,
                new TaskResponse.Reporter(task.getReporterUserId(), reporter == null ? null : reporter.name()),
                task.getProduct().getId(), product == null ? null : product.getName(),
                team == null ? null : new TaskResponse.Team(team.getId(), team.getName()),
                goal == null ? null : new TaskResponse.Goal(goal.getId(), goal.getTitle()),
                task.getDueDate(), overdue, task.getPosition(), task.getCreatedOn(), task.getUpdatedOn());
    }
}
