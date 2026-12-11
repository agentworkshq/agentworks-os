package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.ActivityLogger;
import dev.agentworkshq.os.core.service.CurrentUserContext;
import dev.agentworkshq.os.projects.dto.CreateGoalRequest;
import dev.agentworkshq.os.projects.dto.GoalFilter;
import dev.agentworkshq.os.projects.dto.GoalProgress;
import dev.agentworkshq.os.projects.dto.GoalResponse;
import dev.agentworkshq.os.projects.dto.UpdateGoalRequest;
import dev.agentworkshq.os.projects.entity.Goal;
import dev.agentworkshq.os.projects.entity.GoalHealth;
import dev.agentworkshq.os.projects.entity.GoalStatus;
import dev.agentworkshq.os.projects.entity.Product;
import dev.agentworkshq.os.projects.repository.GoalFigures;
import dev.agentworkshq.os.projects.repository.GoalRepository;
import dev.agentworkshq.os.projects.repository.TaskRepository;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.ServiceException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Goals of the caller's organization. Everybody reads them, administrators and leads change them.
 * How far a goal is and how it is doing is worked out from its tasks whenever it is read.
 */
@Service
public class GoalService {

    /** The most goals of a product whose health the health filter looks at. */
    public static final int HEALTH_FILTER_LIMIT = 500;

    private final GoalRepository goalRepository;
    private final TaskRepository taskRepository;
    private final ProjectLookup lookup;
    private final ProjectAccess access;
    private final GoalMapper mapper;
    private final GoalFigureQueries figureQueries;
    private final CurrentUserContext currentUser;
    private final ActivityLogger activityLogger;

    GoalService(GoalRepository goalRepository, TaskRepository taskRepository, ProjectLookup lookup,
                ProjectAccess access, GoalMapper mapper, GoalFigureQueries figureQueries,
                CurrentUserContext currentUser, ActivityLogger activityLogger) {
        this.goalRepository = goalRepository;
        this.taskRepository = taskRepository;
        this.lookup = lookup;
        this.access = access;
        this.mapper = mapper;
        this.figureQueries = figureQueries;
        this.currentUser = currentUser;
        this.activityLogger = activityLogger;
    }

    @Transactional
    public GoalResponse create(Long productId, CreateGoalRequest request) {
        // Locked like the product's other changes, so that a goal cannot appear on a product being deleted.
        Product product = lookup.productForUpdate(productId);
        access.requireGoalManager();
        requireDatesInOrder(request.startDate(), request.dueDate());
        requireActiveOwner(request.ownerId());
        Goal goal = new Goal();
        goal.setProduct(product);
        goal.setStatus(request.status() == null ? GoalStatus.ACTIVE : request.status());
        goal.setOwnerUserId(request.ownerId());
        apply(goal, request.title(), request.description(), request.startDate(), request.dueDate());
        goalRepository.saveAndFlush(goal);
        activityLogger.log(ProjectActivityAction.GOAL_CREATED,
                "goal " + goal.getId() + ", product " + product.getId() + ", status " + goal.getStatus());
        return mapper.toResponse(goal);
    }

    /** A page of goals, and whether the health filter had to look at only part of the product's goals. */
    public record GoalPage(Page<GoalResponse> page, boolean healthFilterTruncated) {}

    /**
     * The goals of a product. The health of a goal depends on its tasks, so a health filter reads the
     * figures of at most {@link #HEALTH_FILTER_LIMIT} goals, in the order asked for, and filters those. When
     * the product has more goals, the answer covers only the first ones and says so.
     */
    @Transactional(readOnly = true)
    public GoalPage list(Long productId, GoalFilter filter, String sort, String direction, Pageable pageable) {
        Product product = lookup.product(productId);
        return find(product.getId(), filter, sort, direction, pageable);
    }

    /** The active goals the caller owns, in every product of the organization. */
    @Transactional(readOnly = true)
    public Page<GoalResponse> mine(String sort, String direction, Pageable pageable) {
        return find(null, new GoalFilter(GoalStatus.ACTIVE, currentUser.userId(), null), sort, direction, pageable)
                .page();
    }

    @Transactional(readOnly = true)
    public GoalResponse get(Long id) {
        return mapper.toResponse(lookup.goal(id));
    }

    @Transactional
    public GoalResponse update(Long id, UpdateGoalRequest request) {
        Long productId = lookup.productIdOfGoal(id);
        access.requireGoalManager();
        // Product, then the goal: see ProjectLookup.
        lookup.productForUpdate(productId);
        Goal goal = lookup.goalForUpdate(id);
        requireDatesInOrder(request.startDate(), request.dueDate());
        // An unchanged owner is not checked again, so a goal stays editable after its owner was deactivated.
        if (!Objects.equals(request.ownerId(), goal.getOwnerUserId())) {
            requireActiveOwner(request.ownerId());
        }
        GoalStatus before = goal.getStatus();
        goal.setStatus(request.status());
        goal.setOwnerUserId(request.ownerId());
        apply(goal, request.title(), request.description(), request.startDate(), request.dueDate());
        // Written now, so that the response carries the new update time.
        goalRepository.flush();
        activityLogger.log(ProjectActivityAction.GOAL_UPDATED, "goal " + goal.getId());
        if (before != goal.getStatus()) {
            activityLogger.log(ProjectActivityAction.GOAL_STATUS_CHANGED,
                    "goal " + goal.getId() + ", status " + goal.getStatus());
        }
        return mapper.toResponse(goal);
    }

    /** Marks the goal as deleted. Its tasks are kept and no longer belong to any goal. */
    @Transactional
    public void delete(Long id) {
        Long productId = lookup.productIdOfGoal(id);
        access.requireGoalManager();
        // Product, then the goal, then its tasks in the order of their ids: see ProjectLookup.
        lookup.productForUpdate(productId);
        Goal goal = lookup.goalForUpdate(id);
        taskRepository.lockIdsByGoalId(goal.getId());
        taskRepository.unlinkGoal(goal.getId(), Instant.now());
        goal.setDeleted(true);
        activityLogger.log(ProjectActivityAction.GOAL_DELETED, "goal " + goal.getId());
    }

    private GoalPage find(Long productId, GoalFilter filter, String sort, String direction, Pageable pageable) {
        GoalSpecifications.SortField field = sortField(sort);
        boolean ascending = ascending(direction);
        // The order is part of the specification, so the page carries none.
        PageRequest pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        if (filter.health() != null) {
            return findByHealth(productId, filter, field, ascending, pageRequest);
        }
        var spec = GoalSpecifications.matching(currentUser.orgId(), productId, filter.ownerId(), filter.status(),
                field, ascending);
        Page<Goal> page = goalRepository.findAll(spec, pageRequest);
        return new GoalPage(new PageImpl<>(mapper.toResponses(page.getContent()), page.getPageable(),
                page.getTotalElements()), false);
    }

    /**
     * Reads the figures of the goals (status, dates and task counts, no full goals) in one query and
     * works out each health with {@link GoalHealthCalculator}, the same rules as everywhere. Only the goals
     * of the requested page are loaded in full.
     */
    private GoalPage findByHealth(Long productId, GoalFilter filter, GoalSpecifications.SortField field,
                                  boolean ascending, PageRequest pageRequest) {
        LocalDate today = TaskMapper.today();
        GoalFigureQueries.Result read = figureQueries.find(currentUser.orgId(), productId, filter.ownerId(),
                filter.status(), field, ascending, today, HEALTH_FILTER_LIMIT);
        List<GoalFigures> matching = read.figures().stream()
                .filter(figures -> GoalHealthCalculator.of(figures.status(), figures.startDate(), figures.dueDate(),
                        GoalProgress.of(figures.total(), figures.done(), figures.inProgress(), figures.overdue()),
                        today) == filter.health())
                .toList();
        int from = (int) Math.min(pageRequest.getOffset(), matching.size());
        int to = Math.min(from + pageRequest.getPageSize(), matching.size());
        List<GoalFigures> shown = matching.subList(from, to);
        Map<Long, Goal> goals = goalRepository.findAllById(shown.stream().map(GoalFigures::goalId).toList()).stream()
                .collect(Collectors.toMap(Goal::getId, goal -> goal));
        Map<Long, GoalProgress> progress = new HashMap<>();
        List<Goal> pageGoals = new ArrayList<>();
        for (GoalFigures figures : shown) {
            Goal goal = goals.get(figures.goalId());
            if (goal != null) {
                pageGoals.add(goal);
                progress.put(goal.getId(),
                        GoalProgress.of(figures.total(), figures.done(), figures.inProgress(), figures.overdue()));
            }
        }
        return new GoalPage(new PageImpl<>(mapper.toResponses(pageGoals, progress, today), pageRequest,
                matching.size()), read.truncated());
    }

    private static GoalSpecifications.SortField sortField(String sort) {
        return switch (sort == null ? "createdOn" : sort) {
            case "createdOn" -> GoalSpecifications.SortField.CREATED_ON;
            case "dueDate" -> GoalSpecifications.SortField.DUE_DATE;
            case "title" -> GoalSpecifications.SortField.TITLE;
            default -> throw new ServiceException(ErrorMessages.E046);
        };
    }

    private static boolean ascending(String direction) {
        return switch (direction == null ? "desc" : direction.toLowerCase(Locale.ROOT)) {
            case "asc" -> true;
            case "desc" -> false;
            default -> throw new ServiceException(ErrorMessages.E040);
        };
    }

    private void requireActiveOwner(Long ownerId) {
        if (ownerId != null && !currentUser.isOrgMember(ownerId)) {
            throw new ServiceException(ErrorMessages.E043);
        }
    }

    private static void requireDatesInOrder(LocalDate startDate, LocalDate dueDate) {
        if (startDate != null && dueDate != null && startDate.isAfter(dueDate)) {
            throw new ServiceException(ErrorMessages.E047);
        }
    }

    private static void apply(Goal goal, String title, String description, LocalDate startDate, LocalDate dueDate) {
        goal.setTitle(title.strip());
        goal.setDescription(ProjectMapper.optionalText(description));
        goal.setStartDate(startDate);
        goal.setDueDate(dueDate);
    }
}
