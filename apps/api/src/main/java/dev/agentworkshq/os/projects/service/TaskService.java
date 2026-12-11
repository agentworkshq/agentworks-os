package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.ActivityLogger;
import dev.agentworkshq.os.core.service.CurrentUserContext;
import dev.agentworkshq.os.projects.dto.BoardMetadata;
import dev.agentworkshq.os.projects.dto.BoardResponse;
import dev.agentworkshq.os.projects.dto.CreateTaskRequest;
import dev.agentworkshq.os.projects.dto.MoveTaskRequest;
import dev.agentworkshq.os.projects.dto.TaskFilter;
import dev.agentworkshq.os.projects.dto.TaskResponse;
import dev.agentworkshq.os.projects.dto.UpdateTaskRequest;
import dev.agentworkshq.os.projects.entity.Goal;
import dev.agentworkshq.os.projects.entity.GoalStatus;
import dev.agentworkshq.os.projects.entity.Product;
import dev.agentworkshq.os.projects.entity.Task;
import dev.agentworkshq.os.projects.entity.TaskPriority;
import dev.agentworkshq.os.projects.entity.TaskStatus;
import dev.agentworkshq.os.projects.entity.Team;
import dev.agentworkshq.os.projects.repository.TaskCommentRepository;
import dev.agentworkshq.os.projects.repository.TaskRepository;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.ServiceException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tasks of the caller's organization. Everything that adds, moves or removes tasks of a product first
 * locks that product's row and then its tasks, always in this order, so that the positions inside a
 * column stay free of gaps and duplicates when several people work on one board.
 */
@Service
public class TaskService {

    /** The most tasks a board returns. */
    public static final int BOARD_LIMIT = 500;

    /** The board and the facts about it that go into the response metadata. */
    public record Board(BoardResponse data, BoardMetadata metadata) {}

    private final TaskRepository taskRepository;
    private final TaskCommentRepository commentRepository;
    private final ProjectLookup lookup;
    private final ProjectAccess access;
    private final TaskMapper mapper;
    private final CurrentUserContext currentUser;
    private final ActivityLogger activityLogger;

    TaskService(TaskRepository taskRepository, TaskCommentRepository commentRepository, ProjectLookup lookup,
                ProjectAccess access, TaskMapper mapper, CurrentUserContext currentUser,
                ActivityLogger activityLogger) {
        this.taskRepository = taskRepository;
        this.commentRepository = commentRepository;
        this.lookup = lookup;
        this.access = access;
        this.mapper = mapper;
        this.currentUser = currentUser;
        this.activityLogger = activityLogger;
    }

    @Transactional
    public TaskResponse create(Long productId, CreateTaskRequest request) {
        Product product = lookup.productForUpdate(productId);
        access.requireMayAssign(request.assigneeId(), null);
        requireActiveAssignee(request.assigneeId());
        requireTeamOfProduct(request.teamId(), product.getId());
        if (request.goalId() != null) {
            requireNotArchived(lockGoalOfProduct(request.goalId(), product.getId()));
        }
        Task task = new Task();
        task.setProduct(product);
        task.setReporterUserId(currentUser.userId());
        task.setStatus(request.status() == null ? TaskStatus.TODO : request.status());
        task.setPriority(request.priority() == null ? TaskPriority.MEDIUM : request.priority());
        task.setPosition(taskRepository.nextPosition(product.getId(), task.getStatus()));
        task.setAssigneeUserId(request.assigneeId());
        task.setTeamId(request.teamId());
        task.setGoalId(request.goalId());
        applyDetails(task, request.title(), request.description(), request.dueDate());
        taskRepository.saveAndFlush(task);
        activityLogger.log(ProjectActivityAction.TASK_CREATED, "task " + task.getId() + ", product " + product.getId());
        if (task.getAssigneeUserId() != null) {
            logAssigned(task);
        }
        if (task.getGoalId() != null) {
            logGoalChanged(task);
        }
        return mapper.toResponse(task);
    }

    @Transactional(readOnly = true)
    public Page<TaskResponse> list(Long productId, TaskFilter filter, String sort, String direction,
                                   Pageable pageable) {
        Product product = lookup.product(productId);
        return find(product.getId(), null, filter, sort, direction, pageable);
    }

    /** The tasks assigned to the caller in every product of the organization. */
    @Transactional(readOnly = true)
    public Page<TaskResponse> mine(TaskFilter filter, String sort, String direction, Pageable pageable) {
        return find(null, currentUser.userId(), filter, sort, direction, pageable);
    }

    /** @param goalId only the tasks of this goal, or {@code null} for all tasks of the product */
    @Transactional(readOnly = true)
    public Board board(Long productId, Long goalId) {
        Product product = lookup.product(productId);
        PageRequest limit = PageRequest.of(0, BOARD_LIMIT + 1);
        List<Task> tasks = goalId == null ? taskRepository.findBoard(product.getId(), limit)
                : taskRepository.findBoardOfGoal(product.getId(), goalId, limit);
        boolean truncated = tasks.size() > BOARD_LIMIT;
        List<Task> shown = truncated ? tasks.subList(0, BOARD_LIMIT) : tasks;
        Map<TaskStatus, List<TaskResponse>> columns = new EnumMap<>(TaskStatus.class);
        for (TaskStatus status : TaskStatus.values()) {
            columns.put(status, new ArrayList<>());
        }
        for (TaskResponse response : mapper.toResponses(shown)) {
            columns.get(response.status()).add(response);
        }
        return new Board(new BoardResponse(columns), new BoardMetadata(shown.size(), BOARD_LIMIT, truncated));
    }

    @Transactional(readOnly = true)
    public TaskResponse get(Long id) {
        return mapper.toResponse(lookup.task(id));
    }

    @Transactional
    public TaskResponse update(Long id, UpdateTaskRequest request) {
        // Product, then the goal, then the task: see ProjectLookup.
        Long productId = lookup.productIdOfTask(id);
        lookup.productForUpdate(productId);
        Goal newGoal = request.goalId() == null ? null : lockGoalOfProduct(request.goalId(), productId);
        Task task = lookup.taskForUpdate(id);
        access.requireTaskEditor(task);
        // Unchanged people and teams are not checked again, so a task stays editable after its
        // assignee was deactivated or its team deleted.
        boolean assigneeChanged = !Objects.equals(request.assigneeId(), task.getAssigneeUserId());
        if (assigneeChanged) {
            access.requireMayAssign(request.assigneeId(), task.getAssigneeUserId());
            requireActiveAssignee(request.assigneeId());
        }
        if (!Objects.equals(request.teamId(), task.getTeamId())) {
            requireTeamOfProduct(request.teamId(), task.getProduct().getId());
        }
        // Likewise a goal that was archived after the link was made does not stop the task from changing.
        boolean goalChanged = !Objects.equals(request.goalId(), task.getGoalId());
        if (goalChanged && newGoal != null) {
            requireNotArchived(newGoal);
        }
        task.setAssigneeUserId(request.assigneeId());
        task.setTeamId(request.teamId());
        task.setGoalId(request.goalId());
        task.setPriority(request.priority());
        applyDetails(task, request.title(), request.description(), request.dueDate());
        // Written now, so that the response carries the new update time.
        taskRepository.flush();
        activityLogger.log(ProjectActivityAction.TASK_UPDATED, "task " + task.getId());
        if (assigneeChanged) {
            logAssigned(task);
        }
        if (goalChanged) {
            logGoalChanged(task);
        }
        return mapper.toResponse(task);
    }

    /**
     * Puts the task at a place of a column and renumbers the columns it leaves and enters. A place
     * outside the column is moved to its first or last place.
     */
    @Transactional
    public TaskResponse move(Long id, MoveTaskRequest request) {
        Long productId = lookup.productIdOfTask(id);
        lookup.productForUpdate(productId);
        taskRepository.lockIdsByProductId(productId);
        // Read only now: whatever was loaded before the locks may be out of date.
        Task task = lookup.task(id);
        access.requireTaskEditor(task);
        TaskStatus from = task.getStatus();
        TaskStatus to = request.status();
        List<Task> target = new ArrayList<>(taskRepository.findColumn(productId, to));
        target.remove(task);
        if (from != to) {
            List<Task> source = new ArrayList<>(taskRepository.findColumn(productId, from));
            source.remove(task);
            renumber(source);
        }
        int place = Math.clamp(request.position(), 0, target.size());
        target.add(place, task);
        task.setStatus(to);
        renumber(target);
        taskRepository.flush();
        if (from != to) {
            activityLogger.log(ProjectActivityAction.TASK_MOVED, "task " + task.getId() + ", status " + to);
        }
        return mapper.toResponse(task);
    }

    @Transactional
    public void delete(Long id) {
        Long productId = lookup.productIdOfTask(id);
        access.requireTaskManager();
        // Product, then the task: see ProjectLookup.
        lookup.productForUpdate(productId);
        Task task = lookup.taskForUpdate(id);
        commentRepository.softDeleteByTaskId(task.getId(), Instant.now());
        task.setDeleted(true);
        activityLogger.log(ProjectActivityAction.TASK_DELETED, "task " + task.getId());
    }

    private Page<TaskResponse> find(Long productId, Long assigneeId, TaskFilter filter, String sort,
                                    String direction, Pageable pageable) {
        TaskSpecifications.SortField field = sortField(sort);
        boolean ascending = ascending(direction);
        var spec = TaskSpecifications.matching(currentUser.orgId(), productId,
                assigneeId != null ? assigneeId : filter.assigneeId(), filter, TaskMapper.today(), field, ascending);
        // The order is part of the specification, so the page carries none.
        Page<Task> page = taskRepository.findAll(spec, PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
        List<TaskResponse> responses = mapper.toResponses(page.getContent());
        return new PageImpl<>(responses, page.getPageable(), page.getTotalElements());
    }

    private static TaskSpecifications.SortField sortField(String sort) {
        return switch (sort == null ? "createdOn" : sort) {
            case "createdOn" -> TaskSpecifications.SortField.CREATED_ON;
            case "dueDate" -> TaskSpecifications.SortField.DUE_DATE;
            case "priority" -> TaskSpecifications.SortField.PRIORITY;
            default -> throw new ServiceException(ErrorMessages.E039);
        };
    }

    private static boolean ascending(String direction) {
        return switch (direction == null ? "desc" : direction.toLowerCase(Locale.ROOT)) {
            case "asc" -> true;
            case "desc" -> false;
            default -> throw new ServiceException(ErrorMessages.E040);
        };
    }

    private void requireActiveAssignee(Long assigneeId) {
        if (assigneeId != null && !currentUser.isOrgMember(assigneeId)) {
            throw new ServiceException(ErrorMessages.E037);
        }
    }

    /** A team of another organization or a deleted team is reported as missing. */
    private void requireTeamOfProduct(Long teamId, Long productId) {
        if (teamId == null) {
            return;
        }
        Team team = lookup.team(teamId);
        if (!team.getProduct().getId().equals(productId)) {
            throw new ServiceException(ErrorMessages.E038);
        }
    }

    /**
     * Locks a goal of the given product, after the product itself (see {@link ProjectLookup}). A goal of
     * another organization or a deleted one is reported as missing, one of another product as wrong. The
     * product is checked before anything is locked, so that no goal of another product is ever locked here.
     */
    private Goal lockGoalOfProduct(Long goalId, Long productId) {
        if (!lookup.productIdOfGoal(goalId).equals(productId)) {
            throw new ServiceException(ErrorMessages.E044);
        }
        return lookup.goalForUpdate(goalId);
    }

    /** A new link needs a goal that is not archived. */
    private static void requireNotArchived(Goal goal) {
        if (goal.getStatus() == GoalStatus.ARCHIVED) {
            throw new ServiceException(ErrorMessages.E045);
        }
    }

    private static void applyDetails(Task task, String title, String description, LocalDate dueDate) {
        task.setTitle(title.strip());
        task.setDescription(ProjectMapper.optionalText(description));
        task.setDueDate(dueDate);
    }

    private static void renumber(List<Task> column) {
        for (int i = 0; i < column.size(); i++) {
            if (column.get(i).getPosition() != i) {
                column.get(i).setPosition(i);
            }
        }
    }

    private void logGoalChanged(Task task) {
        activityLogger.log(ProjectActivityAction.TASK_GOAL_CHANGED, "task " + task.getId() + ", goal "
                + (task.getGoalId() == null ? "none" : task.getGoalId()));
    }

    private void logAssigned(Task task) {
        activityLogger.log(ProjectActivityAction.TASK_ASSIGNED, "task " + task.getId() + ", assignee "
                + (task.getAssigneeUserId() == null ? "none" : task.getAssigneeUserId()));
    }
}
