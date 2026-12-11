package dev.agentworkshq.os.projects.repository;

import dev.agentworkshq.os.projects.entity.Task;
import dev.agentworkshq.os.projects.entity.TaskStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Every read is limited to one organization, which a task belongs to through its product. */
public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    /** Column by column in the order of the statuses, then by position. */
    String BOARD_ORDER = """
             order by case t.status
                when dev.agentworkshq.os.projects.entity.TaskStatus.TODO then 0
                when dev.agentworkshq.os.projects.entity.TaskStatus.IN_PROGRESS then 1
                when dev.agentworkshq.os.projects.entity.TaskStatus.IN_REVIEW then 2
                else 3 end, t.position, t.id""";

    Optional<Task> findByIdAndProductOrgId(Long id, Long orgId);

    /** Only the product, so that no task is loaded before the product's tasks are locked. */
    @Query("select t.product.id from Task t where t.id = :id and t.product.orgId = :orgId")
    Optional<Long> findProductIdByIdAndOrgId(@Param("id") Long id, @Param("orgId") Long orgId);

    /** Holds the row until the transaction ends, so that changes to one task happen one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select t from Task t
            where t.id = :id and t.product.id in (select p.id from Product p where p.orgId = :orgId)""")
    Optional<Task> lockByIdAndOrgId(@Param("id") Long id, @Param("orgId") Long orgId);

    /**
     * Locks every task of the product until the transaction ends and returns their ids. Native, so that
     * only the rows are locked and none is loaded. Always in the order of the ids.
     */
    @Query(value = "SELECT ID FROM TASKS WHERE PRODUCT_ID = :productId AND IS_DELETED = FALSE ORDER BY ID FOR UPDATE",
            nativeQuery = true)
    List<Long> lockIdsByProductId(@Param("productId") Long productId);

    /**
     * Locks every task of the goal until the transaction ends and returns their ids, always in the order of
     * the ids. Native, so that only the rows are locked and none is loaded.
     */
    @Query(value = "SELECT ID FROM TASKS WHERE GOAL_ID = :goalId AND IS_DELETED = FALSE ORDER BY ID FOR UPDATE",
            nativeQuery = true)
    List<Long> lockIdsByGoalId(@Param("goalId") Long goalId);

    /** One column of the board, from the first task to the last. */
    @Query("""
            select t from Task t
            where t.product.id = :productId and t.status = :status
            order by t.position, t.id""")
    List<Task> findColumn(@Param("productId") Long productId, @Param("status") TaskStatus status);

    /** The position after the last task of a column, 0 for an empty one. */
    @Query("""
            select coalesce(max(t.position), -1) + 1 from Task t
            where t.product.id = :productId and t.status = :status""")
    int nextPosition(@Param("productId") Long productId, @Param("status") TaskStatus status);

    /** The tasks of a product column by column, in the order of the statuses, then by position. */
    @Query("select t from Task t where t.product.id = :productId " + BOARD_ORDER)
    List<Task> findBoard(@Param("productId") Long productId, Pageable pageable);

    /** Like {@link #findBoard}, limited to the tasks of one goal. */
    @Query("select t from Task t where t.product.id = :productId and t.goalId = :goalId " + BOARD_ORDER)
    List<Task> findBoardOfGoal(@Param("productId") Long productId, @Param("goalId") Long goalId, Pageable pageable);

    /** The titles of the tasks of a goal, the newest first. */
    @Query("select t.title from Task t where t.goalId = :goalId order by t.createdOn desc, t.id desc")
    List<String> findTitlesByGoal(@Param("goalId") Long goalId, Pageable pageable);

    /** Takes every task off a goal. A bulk update, so the update time is set here. */
    @Modifying(flushAutomatically = true)
    @Query("update Task t set t.goalId = null, t.updatedOn = :now where t.goalId = :goalId")
    int unlinkGoal(@Param("goalId") Long goalId, @Param("now") Instant now);

    /** Marks all tasks of a product as deleted. A bulk update, so the update time is set here. */
    @Modifying(flushAutomatically = true)
    @Query("update Task t set t.deleted = true, t.updatedOn = :now where t.product.id = :productId")
    int softDeleteByProductId(@Param("productId") Long productId, @Param("now") Instant now);

    /** Tasks of the organization that are not done. Counted in the database, nothing is loaded. */
    @Query("""
            select count(t) from Task t
            where t.product.orgId = :orgId and t.status <> dev.agentworkshq.os.projects.entity.TaskStatus.DONE""")
    long countOpen(@Param("orgId") Long orgId);

    /** Open tasks whose due date lies before the given day. */
    @Query("""
            select count(t) from Task t
            where t.product.orgId = :orgId and t.status <> dev.agentworkshq.os.projects.entity.TaskStatus.DONE
              and t.dueDate < :today""")
    long countOverdue(@Param("orgId") Long orgId, @Param("today") LocalDate today);

    /** Open tasks assigned to one person. */
    @Query("""
            select count(t) from Task t
            where t.product.orgId = :orgId and t.assigneeUserId = :userId
              and t.status <> dev.agentworkshq.os.projects.entity.TaskStatus.DONE""")
    long countOpenAssignedTo(@Param("orgId") Long orgId, @Param("userId") Long userId);
}
