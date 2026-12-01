package dev.agentworkshq.os.core.repository;

import dev.agentworkshq.os.core.entity.Organization;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrganizationRepository extends JpaRepository<Organization, Long> {

    /** Holds the row until the transaction ends, so that changes to who administers it happen one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Organization o where o.id = :id")
    Optional<Organization> lockById(@Param("id") Long id);

    // Native on purpose: a soft-deleted organization still occupies its slug in the unique constraint.
    @Query(value = "SELECT EXISTS (SELECT 1 FROM ORGANIZATIONS WHERE SLUG = :slug)", nativeQuery = true)
    boolean isSlugTaken(@Param("slug") String slug);
}
