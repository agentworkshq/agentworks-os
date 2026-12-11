package dev.agentworkshq.os.projects.repository;

import dev.agentworkshq.os.projects.entity.Goal;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Every read is limited to one organization, which a goal belongs to through its product. */
public interface GoalRepository extends JpaRepository<Goal, Long>, JpaSpecificationExecutor<Goal> {

    Optional<Goal> findByIdAndProductOrgId(Long id, Long orgId);

    /** Only the product, so that nothing is locked or loaded before the product has been locked. */
    @Query("select g.product.id from Goal g where g.id = :id and g.product.orgId = :orgId")
    Optional<Long> findProductIdByIdAndOrgId(@Param("id") Long id, @Param("orgId") Long orgId);

    /** Holds the row until the transaction ends, so that changes to one goal happen one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select g from Goal g
            where g.id = :id and g.product.id in (select p.id from Product p where p.orgId = :orgId)""")
    Optional<Goal> lockByIdAndOrgId(@Param("id") Long id, @Param("orgId") Long orgId);

    /** Counts the tasks of all given goals in one query. A goal without tasks has no row. */
    @Query("""
            select new dev.agentworkshq.os.projects.repository.GoalTaskCounts(t.goalId, count(t),
                count(case when t.status = dev.agentworkshq.os.projects.entity.TaskStatus.DONE then 1 end),
                count(case when t.status in (dev.agentworkshq.os.projects.entity.TaskStatus.IN_PROGRESS,
                    dev.agentworkshq.os.projects.entity.TaskStatus.IN_REVIEW) then 1 end),
                count(case when t.dueDate < :today
                    and t.status <> dev.agentworkshq.os.projects.entity.TaskStatus.DONE then 1 end))
            from Task t
            where t.goalId in :goalIds
            group by t.goalId""")
    List<GoalTaskCounts> countTasks(@Param("goalIds") Collection<Long> goalIds, @Param("today") LocalDate today);

    /** Dates and task counts of the active goals of the organization by id, one row each, in one query. */
    @Query("""
            select new dev.agentworkshq.os.projects.repository.ActiveGoalFigures(g.id, g.startDate, g.dueDate,
                count(t),
                count(case when t.status = dev.agentworkshq.os.projects.entity.TaskStatus.DONE then 1 end),
                count(case when t.status in (dev.agentworkshq.os.projects.entity.TaskStatus.IN_PROGRESS,
                    dev.agentworkshq.os.projects.entity.TaskStatus.IN_REVIEW) then 1 end),
                count(case when t.dueDate < :today
                    and t.status <> dev.agentworkshq.os.projects.entity.TaskStatus.DONE then 1 end))
            from Goal g left join Task t on t.goalId = g.id and t.deleted = false
            where g.product.orgId = :orgId
              and g.status = dev.agentworkshq.os.projects.entity.GoalStatus.ACTIVE
            group by g.id, g.startDate, g.dueDate
            order by g.id""")
    List<ActiveGoalFigures> activeGoalFigures(@Param("orgId") Long orgId, @Param("today") LocalDate today,
                                              Pageable pageable);

    /** Marks all goals of a product as deleted. A bulk update, so the update time is set here. */
    @Modifying(flushAutomatically = true)
    @Query("update Goal g set g.deleted = true, g.updatedOn = :now where g.product.id = :productId")
    int softDeleteByProductId(@Param("productId") Long productId, @Param("now") Instant now);
}
