package dev.agentworkshq.os.core.repository;

import dev.agentworkshq.os.core.dto.ActivityLogResponse;
import dev.agentworkshq.os.core.entity.ActivityLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {

    /**
     * The entries of one organization, newest first. Built in the query, so no entity is loaded and
     * the user's name arrives with the row. The order is part of the query: do not pass a sort.
     */
    @Query(value = """
            select new dev.agentworkshq.os.core.dto.ActivityLogResponse(a.id, a.createdOn, a.action, a.detail, u.name)
            from ActivityLog a join a.user u
            where a.orgId = :orgId
            order by a.createdOn desc, a.id desc""",
            countQuery = """
            select count(a) from ActivityLog a join a.user u
            where a.orgId = :orgId""")
    Page<ActivityLogResponse> findResponsesByOrgId(@Param("orgId") Long orgId, Pageable pageable);
}
