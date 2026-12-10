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

    /** The one active membership of a person, if any. The account itself may be inactive. */
    @EntityGraph(attributePaths = {"user", "organization"})
    @Query("select m from OrgMember m where m.user.id = :userId and m.active = true")
    Optional<OrgMember> findActiveByUserId(@Param("userId") Long userId);

    /** The membership in one organization, active or not. */
    @EntityGraph(attributePaths = {"user", "organization"})
    Optional<OrgMember> findByUserIdAndOrganizationId(Long userId, Long organizationId);

    /** Everyone with a membership in the organization, active or not, ordered by name. */
    @Query(value = """
            select m from OrgMember m join fetch m.user u join fetch m.organization o
            where o.id = :orgId and u.active = true
            order by lower(u.name), u.id""",
            countQuery = """
            select count(m) from OrgMember m join m.user u
            where m.organization.id = :orgId and u.active = true""")
    Page<OrgMember> findAllInOrg(@Param("orgId") Long orgId, Pageable pageable);

    @Query("""
            select m from OrgMember m join fetch m.user u
            where m.organization.id = :orgId and u.id in :userIds and m.active = true and u.active = true""")
    List<OrgMember> findActiveByUserIds(@Param("orgId") Long orgId, @Param("userIds") Collection<Long> userIds);

    /** The memberships of the given users in one organization, active or not. Removed ones are left out. */
    @Query("""
            select m from OrgMember m join fetch m.user u
            where m.organization.id = :orgId and u.id in :userIds""")
    List<OrgMember> findByUserIds(@Param("orgId") Long orgId, @Param("userIds") Collection<Long> userIds);

    @Query("""
            select count(m) from OrgMember m join m.user u
            where m.organization.id = :orgId and m.active = true and u.active = true""")
    long countActive(@Param("orgId") Long orgId);

    /** Whether somebody other than the given user can still administer the organization. */
    @Query("""
            select count(m) > 0 from OrgMember m join m.user u
            where m.organization.id = :orgId and m.role = dev.agentworkshq.os.core.service.Role.ADMIN
              and m.active = true and u.active = true and u.id <> :userId""")
    boolean existsOtherActiveAdmin(@Param("orgId") Long orgId, @Param("userId") Long userId);

    /** Whether the address belongs to someone who is currently a member of the organization. */
    @Query("""
            select count(m) > 0 from OrgMember m join m.user u
            where m.organization.id = :orgId and u.email = :email and m.active = true""")
    boolean isActiveMember(@Param("orgId") Long orgId, @Param("email") String email);

    /** Whether the address belongs to someone who is currently a member of any organization. */
    @Query("""
            select count(m) > 0 from OrgMember m join m.user u
            where u.email = :email and m.active = true""")
    boolean hasActiveMembership(@Param("email") String email);

    // Native on purpose: a removed membership still occupies its place in the unique constraint.
    @Query(value = "SELECT * FROM ORG_MEMBERS WHERE ORG_ID = :orgId AND USER_ID = :userId", nativeQuery = true)
    Optional<OrgMember> findIncludingRemoved(@Param("orgId") Long orgId, @Param("userId") Long userId);
}
