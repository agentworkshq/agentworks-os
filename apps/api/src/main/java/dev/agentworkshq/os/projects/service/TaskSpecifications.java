package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.projects.dto.TaskFilter;
import dev.agentworkshq.os.projects.entity.Task;
import dev.agentworkshq.os.projects.entity.TaskPriority;
import dev.agentworkshq.os.projects.entity.TaskStatus;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/** Builds the task list queries. Sorting is done here, so only the fields named below can be used. */
final class TaskSpecifications {

    private static final char ESCAPE = '\\';

    private TaskSpecifications() {
    }

    /** The fields tasks can be sorted by. */
    enum SortField { CREATED_ON, DUE_DATE, PRIORITY }

    static Specification<Task> matching(Long orgId, Long productId, Long assigneeId, TaskFilter filter,
                                        LocalDate today, SortField sortField, boolean ascending) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            where.add(cb.equal(root.get("product").get("orgId"), orgId));
            if (productId != null) {
                where.add(cb.equal(root.get("product").get("id"), productId));
            }
            if (assigneeId != null) {
                where.add(cb.equal(root.get("assigneeUserId"), assigneeId));
            }
            if (filter.status() != null) {
                where.add(cb.equal(root.get("status"), filter.status()));
            }
            if (filter.priority() != null) {
                where.add(cb.equal(root.get("priority"), filter.priority()));
            }
            if (filter.teamId() != null) {
                where.add(cb.equal(root.get("teamId"), filter.teamId()));
            }
            if (filter.goalId() != null) {
                where.add(cb.equal(root.get("goalId"), filter.goalId()));
            }
            if (filter.dueBefore() != null) {
                where.add(cb.lessThan(root.<LocalDate>get("dueDate"), filter.dueBefore()));
            }
            if (filter.overdue() != null) {
                Predicate overdue = cb.and(cb.lessThan(root.<LocalDate>get("dueDate"), today),
                        cb.notEqual(root.get("status"), TaskStatus.DONE));
                // A missing due date makes the comparison unknown, so it has to be named for "not overdue".
                where.add(filter.overdue() ? overdue
                        : cb.or(cb.isNull(root.get("dueDate")), cb.not(overdue)));
            }
            if (filter.search() != null && !filter.search().isBlank()) {
                String pattern = "%" + escape(filter.search().strip().toLowerCase(Locale.ROOT)) + "%";
                where.add(cb.like(cb.lower(root.get("title")), pattern, ESCAPE));
            }
            // The count query has no order.
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                query.orderBy(order(root, cb, sortField, ascending));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
    }

    /** Makes %, _ and the escape character itself match only themselves. */
    static String escape(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static List<Order> order(Root<Task> root, CriteriaBuilder cb, SortField field, boolean ascending) {
        List<Order> orders = new ArrayList<>();
        Expression<?> key;
        switch (field) {
            case DUE_DATE -> {
                // Tasks without a due date come last in both directions.
                orders.add(cb.asc(cb.<Integer>selectCase().when(cb.isNull(root.get("dueDate")), 1).otherwise(0)));
                key = root.get("dueDate");
            }
            case PRIORITY -> key = cb.<Integer>selectCase()
                    .when(cb.equal(root.get("priority"), TaskPriority.LOW), 0)
                    .when(cb.equal(root.get("priority"), TaskPriority.MEDIUM), 1)
                    .when(cb.equal(root.get("priority"), TaskPriority.HIGH), 2)
                    .otherwise(3);
            default -> key = root.get("createdOn");
        }
        orders.add(ascending ? cb.asc(key) : cb.desc(key));
        orders.add(ascending ? cb.asc(root.get("id")) : cb.desc(root.get("id")));
        return orders;
    }
}
