package dev.agentworkshq.os.projects.repository;

import dev.agentworkshq.os.projects.entity.TaskComment;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Every read is limited to one organization, which a comment belongs to through its task and product. */
public interface TaskCommentRepository extends JpaRepository<TaskComment, Long> {

    @Query("select c from TaskComment c where c.id = :id and c.task.product.orgId = :orgId")
    Optional<TaskComment> findByIdAndOrgId(@Param("id") Long id, @Param("orgId") Long orgId);

    /** The pageable must carry no sort: the order is oldest first, whatever the caller asks. */
    @Query(value = "select c from TaskComment c where c.task.id = :taskId order by c.createdOn, c.id",
            countQuery = "select count(c) from TaskComment c where c.task.id = :taskId")
    Page<TaskComment> findByTask(@Param("taskId") Long taskId, Pageable pageable);

    /** The newest comments of a task, the newest first. The pageable must carry no sort. */
    @Query("select c from TaskComment c where c.task.id = :taskId order by c.createdOn desc, c.id desc")
    List<TaskComment> findNewest(@Param("taskId") Long taskId, Pageable pageable);

    /** Marks all comments of a task as deleted. A bulk update, so the update time is set here. */
    @Modifying(flushAutomatically = true)
    @Query("update TaskComment c set c.deleted = true, c.updatedOn = :now where c.task.id = :taskId")
    int softDeleteByTaskId(@Param("taskId") Long taskId, @Param("now") Instant now);

    /** Marks the comments of all tasks of a product as deleted. Run before the tasks themselves are. */
    @Modifying(flushAutomatically = true)
    @Query("""
            update TaskComment c set c.deleted = true, c.updatedOn = :now
            where c.task.id in (select t.id from Task t where t.product.id = :productId)""")
    int softDeleteByProductId(@Param("productId") Long productId, @Param("now") Instant now);
}
