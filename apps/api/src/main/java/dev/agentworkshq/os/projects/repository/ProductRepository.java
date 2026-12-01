package dev.agentworkshq.os.projects.repository;

import dev.agentworkshq.os.projects.entity.Product;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Every read is limited to one organization. */
public interface ProductRepository extends JpaRepository<Product, Long> {

    Page<Product> findByOrgId(Long orgId, Pageable pageable);

    Optional<Product> findByIdAndOrgId(Long id, Long orgId);

    long countByOrgId(Long orgId);

    /** Holds the row until the transaction ends, so that changes to one product happen one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id and p.orgId = :orgId")
    Optional<Product> lockByIdAndOrgId(@Param("id") Long id, @Param("orgId") Long orgId);
}
