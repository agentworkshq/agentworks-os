package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.projects.entity.Goal;
import dev.agentworkshq.os.projects.entity.GoalStatus;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/** Builds the goal list queries. Sorting is done here, so only the fields named below can be used. */
final class GoalSpecifications {

    private GoalSpecifications() {
    }

    /** The fields goals can be sorted by. */
    enum SortField { CREATED_ON, DUE_DATE, TITLE }

    /**
     * @param productId only the goals of this product, or {@code null} for the whole organization
     * @param ownerId only the goals of this owner, or {@code null}
     * @param status only goals with this status, or {@code null}
     */
    static Specification<Goal> matching(Long orgId, Long productId, Long ownerId, GoalStatus status,
                                        SortField sortField, boolean ascending) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            where.add(cb.equal(root.get("product").get("orgId"), orgId));
            if (productId != null) {
                where.add(cb.equal(root.get("product").get("id"), productId));
            }
            if (ownerId != null) {
                where.add(cb.equal(root.get("ownerUserId"), ownerId));
            }
            if (status != null) {
                where.add(cb.equal(root.get("status"), status));
            }
            // The count query has no order.
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                query.orderBy(order(root, cb, sortField, ascending));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
    }

    private static List<Order> order(Root<Goal> root, CriteriaBuilder cb, SortField field, boolean ascending) {
        List<Order> orders = new ArrayList<>();
        Expression<?> key;
        switch (field) {
            case DUE_DATE -> {
                // Goals without a due date come last in both directions.
                orders.add(cb.asc(cb.<Integer>selectCase().when(cb.isNull(root.get("dueDate")), 1).otherwise(0)));
                key = root.get("dueDate");
            }
            case TITLE -> key = cb.lower(root.get("title"));
            default -> key = root.get("createdOn");
        }
        orders.add(ascending ? cb.asc(key) : cb.desc(key));
        orders.add(ascending ? cb.asc(root.get("id")) : cb.desc(root.get("id")));
        return orders;
    }
}
