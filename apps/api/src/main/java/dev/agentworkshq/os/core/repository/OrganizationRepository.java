package dev.agentworkshq.os.core.repository;

import dev.agentworkshq.os.core.entity.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrganizationRepository extends JpaRepository<Organization, Long> {

    // Native on purpose: a soft-deleted organization still occupies its slug in the unique constraint.
    @Query(value = "SELECT EXISTS (SELECT 1 FROM ORGANIZATIONS WHERE SLUG = :slug)", nativeQuery = true)
    boolean isSlugTaken(@Param("slug") String slug);
}
