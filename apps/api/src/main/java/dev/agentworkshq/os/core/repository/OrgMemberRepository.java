package dev.agentworkshq.os.core.repository;

import dev.agentworkshq.os.core.entity.OrgMember;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrgMemberRepository extends JpaRepository<OrgMember, Long> {

    @EntityGraph(attributePaths = {"user", "organization"})
    Optional<OrgMember> findFirstByUserIdOrderByIdAsc(Long userId);

    @EntityGraph(attributePaths = {"user", "organization"})
    Optional<OrgMember> findByUserIdAndOrganizationId(Long userId, Long organizationId);

    @Query(value = """
            select m from OrgMember m join fetch m.user u
            where m.organization.id = :orgId and u.active = true
            order by lower(u.name), u.id""",
            countQuery = """
            select count(m) from OrgMember m join m.user u
            where m.organization.id = :orgId and u.active = true""")
    Page<OrgMember> findActive(@Param("orgId") Long orgId, Pageable pageable);

    @Query("""
            select m from OrgMember m join fetch m.user u
            where m.organization.id = :orgId and u.id in :userIds and u.active = true""")
    List<OrgMember> findActiveByUserIds(@Param("orgId") Long orgId, @Param("userIds") Collection<Long> userIds);

    /** Whether the address belongs to someone who is currently a member of the organization. */
    @Query("""
            select count(m) > 0 from OrgMember m join m.user u
            where m.organization.id = :orgId and u.email = :email and m.active = true""")
    boolean isActiveMember(@Param("orgId") Long orgId, @Param("email") String email);

    // Native on purpose: a removed membership still occupies its place in the unique constraint.
    @Query(value = "SELECT * FROM ORG_MEMBERS WHERE ORG_ID = :orgId AND USER_ID = :userId", nativeQuery = true)
    Optional<OrgMember> findIncludingRemoved(@Param("orgId") Long orgId, @Param("userId") Long userId);
}
