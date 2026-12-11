package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.CurrentUserContext;
import dev.agentworkshq.os.projects.entity.Goal;
import dev.agentworkshq.os.projects.entity.Product;
import dev.agentworkshq.os.projects.entity.Task;
import dev.agentworkshq.os.projects.entity.TaskComment;
import dev.agentworkshq.os.projects.entity.Team;
import dev.agentworkshq.os.projects.repository.GoalRepository;
import dev.agentworkshq.os.projects.repository.ProductRepository;
import dev.agentworkshq.os.projects.repository.TaskCommentRepository;
import dev.agentworkshq.os.projects.repository.TaskRepository;
import dev.agentworkshq.os.projects.repository.TeamRepository;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Component;

/**
 * The order in which rows are locked. Every code path that locks rows follows it, so that two requests can
 * wait for each other's rows but never both wait for the other:
 *
 * <ol>
 *   <li>the product, with {@link #productForUpdate};</li>
 *   <li>then the goals involved, with {@link #goalForUpdate};</li>
 *   <li>then the task rows, one task with {@link #taskForUpdate}, several in ascending order of their ids
 *       (the {@code lockIds…} queries of the task repository, which also come before any bulk update).</li>
 * </ol>
 *
 * Teams are locked with the product or on their own, and never together with goals or tasks. Because the
 * product comes first, a caller that starts from a goal or a task first reads only the id of its product
 * ({@link #productIdOfGoal}, {@link #productIdOfTask}), which takes no lock, and checks who may do the
 * change before it locks anything.
 *
 * <p>Finds products and teams of the caller's organization. Anything else, including deleted rows, is
 * reported as not found. The {@code ForUpdate} methods need a read-write transaction.
 * {@link TeamLookup} is the exception: its callers name the organization themselves.
 */
@Component
class ProjectLookup implements TeamLookup {

    private final ProductRepository productRepository;
    private final TeamRepository teamRepository;
    private final TaskRepository taskRepository;
    private final TaskCommentRepository commentRepository;
    private final GoalRepository goalRepository;
    private final CurrentUserContext currentUser;

    ProjectLookup(ProductRepository productRepository, TeamRepository teamRepository,
                  TaskRepository taskRepository, TaskCommentRepository commentRepository,
                  GoalRepository goalRepository, CurrentUserContext currentUser) {
        this.productRepository = productRepository;
        this.teamRepository = teamRepository;
        this.taskRepository = taskRepository;
        this.commentRepository = commentRepository;
        this.goalRepository = goalRepository;
        this.currentUser = currentUser;
    }

    @Override
    public boolean existsInOrg(Long teamId, Long orgId) {
        return teamRepository.findByIdAndProductOrgId(teamId, orgId).isPresent();
    }

    Product product(Long id) {
        return productRepository.findByIdAndOrgId(id, currentUser.orgId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E012));
    }

    Product productForUpdate(Long id) {
        return productRepository.lockByIdAndOrgId(id, currentUser.orgId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E012));
    }

    Team team(Long id) {
        return teamRepository.findByIdAndProductOrgId(id, currentUser.orgId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E013));
    }

    Team teamForUpdate(Long id) {
        return teamRepository.lockByIdAndOrgId(id, currentUser.orgId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E013));
    }

    Task task(Long id) {
        return taskRepository.findByIdAndProductOrgId(id, currentUser.orgId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E036));
    }

    Task taskForUpdate(Long id) {
        return taskRepository.lockByIdAndOrgId(id, currentUser.orgId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E036));
    }

    /** The product of a task, found without loading the task itself. */
    Long productIdOfTask(Long id) {
        return taskRepository.findProductIdByIdAndOrgId(id, currentUser.orgId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E036));
    }

    /** The product of a goal, found without loading or locking the goal itself. */
    Long productIdOfGoal(Long id) {
        return goalRepository.findProductIdByIdAndOrgId(id, currentUser.orgId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E042));
    }

    Goal goal(Long id) {
        return goalRepository.findByIdAndProductOrgId(id, currentUser.orgId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E042));
    }

    Goal goalForUpdate(Long id) {
        return goalRepository.lockByIdAndOrgId(id, currentUser.orgId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E042));
    }

    TaskComment comment(Long id) {
        return commentRepository.findByIdAndOrgId(id, currentUser.orgId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E041));
    }
}
