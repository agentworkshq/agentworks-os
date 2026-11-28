package dev.agentworkshq.os.core.repository;

import dev.agentworkshq.os.core.entity.OrgMember;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrgMemberRepository extends JpaRepository<OrgMember, Long> {

    @EntityGraph(attributePaths = {"user", "organization"})
    Optional<OrgMember> findFirstByUserIdOrderByIdAsc(Long userId);

    @EntityGraph(attributePaths = {"user", "organization"})
    Optional<OrgMember> findByUserIdAndOrganizationId(Long userId, Long organizationId);
}
