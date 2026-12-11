package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.MemberDirectory;
import dev.agentworkshq.os.projects.dto.GoalProgress;
import dev.agentworkshq.os.projects.dto.GoalResponse;
import dev.agentworkshq.os.projects.entity.Goal;
import dev.agentworkshq.os.projects.entity.Product;
import dev.agentworkshq.os.projects.repository.ProductRepository;
import dev.agentworkshq.os.projects.repository.GoalRepository;
import dev.agentworkshq.os.projects.repository.GoalTaskCounts;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Turns goals into responses. The owners and the task counts of a whole list are read in one query
 * each, however many goals it has.
 */
@Component
class GoalMapper {

    private final MemberDirectory memberDirectory;
    private final GoalRepository goalRepository;
    private final ProductRepository productRepository;

    GoalMapper(MemberDirectory memberDirectory, GoalRepository goalRepository, ProductRepository productRepository) {
        this.memberDirectory = memberDirectory;
        this.goalRepository = goalRepository;
        this.productRepository = productRepository;
    }

    GoalResponse toResponse(Goal goal) {
        return toResponses(List.of(goal)).get(0);
    }

    List<GoalResponse> toResponses(List<Goal> goals) {
        if (goals.isEmpty()) {
            return List.of();
        }
        LocalDate today = TaskMapper.today();
        return toResponses(goals, progress(goals, today), today);
    }

    /** For callers that already counted the tasks of these goals. A goal missing from the map has none. */
    List<GoalResponse> toResponses(List<Goal> goals, Map<Long, GoalProgress> progress, LocalDate today) {
        if (goals.isEmpty()) {
            return List.of();
        }
        Set<Long> ownerIds = goals.stream().map(Goal::getOwnerUserId).filter(id -> id != null)
                .collect(Collectors.toSet());
        Map<Long, MemberDirectory.Member> owners = memberDirectory.members(ownerIds);
        // The names of the products of the whole list, in one query.
        Map<Long, String> productNames = productRepository
                .findAllById(goals.stream().map(goal -> goal.getProduct().getId()).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Product::getId, Product::getName));
        return goals.stream().map(goal -> toResponse(goal, owners, productNames,
                progress.getOrDefault(goal.getId(), GoalProgress.EMPTY), today)).toList();
    }

    /** The progress of each goal, found with one query. A goal without tasks is missing from the result. */
    Map<Long, GoalProgress> progress(List<Goal> goals, LocalDate today) {
        if (goals.isEmpty()) {
            return Map.of();
        }
        Map<Long, GoalProgress> result = new HashMap<>();
        for (GoalTaskCounts counts : goalRepository.countTasks(goals.stream().map(Goal::getId).toList(), today)) {
            result.put(counts.goalId(),
                    GoalProgress.of(counts.total(), counts.done(), counts.inProgress(), counts.overdue()));
        }
        return result;
    }

    /** Its health is worked out for the given day; see {@link GoalHealthCalculator}. */
    private static GoalResponse toResponse(Goal goal, Map<Long, MemberDirectory.Member> owners,
                                          Map<Long, String> productNames, GoalProgress progress, LocalDate today) {
        GoalResponse.Owner owner = null;
        if (goal.getOwnerUserId() != null) {
            MemberDirectory.Member member = owners.get(goal.getOwnerUserId());
            owner = new GoalResponse.Owner(goal.getOwnerUserId(), member == null ? null : member.name(),
                    member != null && member.active());
        }
        return new GoalResponse(goal.getId(), goal.getProduct().getId(),
                productNames.get(goal.getProduct().getId()), goal.getTitle(), goal.getDescription(),
                goal.getStatus(), owner, goal.getStartDate(), goal.getDueDate(), progress,
                GoalHealthCalculator.of(goal.getStatus(), goal.getStartDate(), goal.getDueDate(), progress, today),
                goal.getCreatedOn(), goal.getUpdatedOn());
    }
}
