package dev.agentworkshq.os.core.repository;

import dev.agentworkshq.os.core.entity.Invite;
import dev.agentworkshq.os.core.service.InviteStatus;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** The {@code lock} methods hold the row until the transaction ends. */
public interface InviteRepository extends JpaRepository<Invite, Long> {

    Page<Invite> findByOrgId(Long orgId, Pageable pageable);

    Optional<Invite> findByOrgIdAndEmailAndStatus(Long orgId, String email, InviteStatus status);

    Optional<Invite> findByTokenHash(String tokenHash);

    /** Invites that are still waiting for an answer: not accepted, revoked or past their expiry time. */
    @Query("""
            select count(i) from Invite i
            where i.orgId = :orgId and i.status = dev.agentworkshq.os.core.service.InviteStatus.PENDING
              and i.expiresAt > :now""")
    long countOpen(@Param("orgId") Long orgId, @Param("now") java.time.Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invite i where i.tokenHash = :tokenHash")
    Optional<Invite> lockByTokenHash(@Param("tokenHash") String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invite i where i.id = :id and i.orgId = :orgId")
    Optional<Invite> lockByIdAndOrgId(@Param("id") Long id, @Param("orgId") Long orgId);
}
