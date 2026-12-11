package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.projects.entity.GoalStatus;
import dev.agentworkshq.os.projects.repository.GoalFigures;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Reads the figures of goals, one row per goal and in one query, in the order the goal list uses. The
 * query text is made only of the fixed pieces below, never of request values, which are bound as parameters.
 */
@Component
class GoalFigureQueries {

    /** The figures that were read, and whether there were more goals than the limit allowed. */
    record Result(List<GoalFigures> figures, boolean truncated) {}

    private static final String SELECT = """
            select new dev.agentworkshq.os.projects.repository.GoalFigures(g.id, g.status, g.startDate, g.dueDate,
                count(t),
                count(case when t.status = dev.agentworkshq.os.projects.entity.TaskStatus.DONE then 1 end),
                count(case when t.status in (dev.agentworkshq.os.projects.entity.TaskStatus.IN_PROGRESS,
                    dev.agentworkshq.os.projects.entity.TaskStatus.IN_REVIEW) then 1 end),
                count(case when t.dueDate < :today
                    and t.status <> dev.agentworkshq.os.projects.entity.TaskStatus.DONE then 1 end))
            from Goal g left join Task t on t.goalId = g.id and t.deleted = false
            where g.product.orgId = :orgId and g.product.id = :productId""";

    private static final String GROUP = " group by g.id, g.status, g.startDate, g.dueDate, g.title, g.createdOn";

    @PersistenceContext
    private EntityManager entityManager;

    /**
     * @param ownerId only the goals of this owner, or {@code null}
     * @param status only goals with this status, or {@code null}
     * @param limit the most goals read; one more is looked for, to know whether the limit cut anything
     */
    Result find(Long orgId, Long productId, Long ownerId, GoalStatus status, GoalSpecifications.SortField field,
                boolean ascending, LocalDate today, int limit) {
        StringBuilder jpql = new StringBuilder(SELECT);
        if (ownerId != null) {
            jpql.append(" and g.ownerUserId = :ownerId");
        }
        if (status != null) {
            jpql.append(" and g.status = :status");
        }
        jpql.append(GROUP).append(" order by ").append(order(field, ascending));
        var query = entityManager.createQuery(jpql.toString(), GoalFigures.class)
                .setParameter("orgId", orgId).setParameter("productId", productId).setParameter("today", today);
        if (ownerId != null) {
            query.setParameter("ownerId", ownerId);
        }
        if (status != null) {
            query.setParameter("status", status);
        }
        List<GoalFigures> rows = query.setMaxResults(limit + 1).getResultList();
        return rows.size() > limit ? new Result(rows.subList(0, limit), true) : new Result(rows, false);
    }

    /** The same order as the goal list: the chosen field, then the id; goals without a due date come last. */
    private static String order(GoalSpecifications.SortField field, boolean ascending) {
        String direction = ascending ? "asc" : "desc";
        return switch (field) {
            case DUE_DATE -> "case when g.dueDate is null then 1 else 0 end, g.dueDate " + direction
                    + ", g.id " + direction;
            case TITLE -> "lower(g.title) " + direction + ", g.id " + direction;
            case CREATED_ON -> "g.createdOn " + direction + ", g.id " + direction;
        };
    }
}
