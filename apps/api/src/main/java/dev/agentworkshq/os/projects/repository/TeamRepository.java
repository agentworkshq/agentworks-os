package dev.agentworkshq.os.projects.repository;

import dev.agentworkshq.os.projects.entity.Team;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Every read is limited to one organization, which a team belongs to through its product. */
public interface TeamRepository extends JpaRepository<Team, Long> {

    Page<Team> findByProductIdAndProductOrgId(Long productId, Long orgId, Pageable pageable);

    Optional<Team> findByIdAndProductOrgId(Long id, Long orgId);

    boolean existsByProductIdAndProductOrgId(Long productId, Long orgId);

    long countByProductOrgId(Long orgId);

    /** Holds the row until the transaction ends, so that changes to one team happen one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select t from Team t
            where t.id = :id and t.product.id in (select p.id from Product p where p.orgId = :orgId)""")
    Optional<Team> lockByIdAndOrgId(@Param("id") Long id, @Param("orgId") Long orgId);

    /** Locks in the order of the ids, like every operation that locks more than one team. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select t from Team t
            where t.product.id in (select p.id from Product p where p.orgId = :orgId)
            order by t.id""")
    List<Team> lockAllByOrgId(@Param("orgId") Long orgId);
}
