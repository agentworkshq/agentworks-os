package dev.agentworkshq.os.projects.repository;

import dev.agentworkshq.os.projects.entity.TeamMember;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Every read is limited to one organization, which a membership belongs to through its team. */
public interface TeamMemberRepository extends JpaRepository<TeamMember, Long> {

    Page<TeamMember> findByTeamIdAndTeamProductOrgId(Long teamId, Long orgId, Pageable pageable);

    List<TeamMember> findByTeamIdAndTeamProductOrgId(Long teamId, Long orgId);

    /** All teams of the organization the person is on. */
    List<TeamMember> findByUserIdAndTeamProductOrgId(Long userId, Long orgId);

    Optional<TeamMember> findByTeamIdAndUserIdAndTeamProductOrgId(Long teamId, Long userId, Long orgId);

    // Native on purpose: a removed membership still occupies its place in the unique constraint.
    @Query(value = """
            SELECT m.* FROM TEAM_MEMBERS m
            JOIN TEAMS t ON t.ID = m.TEAM_ID
            JOIN PRODUCTS p ON p.ID = t.PRODUCT_ID
            WHERE m.TEAM_ID = :teamId AND m.USER_ID = :userId AND p.ORG_ID = :orgId""", nativeQuery = true)
    Optional<TeamMember> findIncludingRemoved(@Param("teamId") Long teamId, @Param("userId") Long userId,
                                              @Param("orgId") Long orgId);
}
