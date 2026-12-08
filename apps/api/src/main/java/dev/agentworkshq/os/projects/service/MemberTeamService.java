package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.ActivityLogger;
import dev.agentworkshq.os.core.service.CurrentUserContext;
import dev.agentworkshq.os.core.service.MemberDirectory;
import dev.agentworkshq.os.projects.dto.MemberTeamRequest;
import dev.agentworkshq.os.projects.dto.TeamMemberResponse;
import dev.agentworkshq.os.projects.entity.Team;
import dev.agentworkshq.os.projects.entity.TeamMember;
import dev.agentworkshq.os.projects.entity.TeamRole;
import dev.agentworkshq.os.projects.repository.TeamMemberRepository;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.ResourceAlreadyExistException;
import dev.agentworkshq.os.shared.exception.ResourceNotFoundException;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Moving a person between the teams of the organization. */
@Service
public class MemberTeamService {

    private final TeamMemberRepository teamMemberRepository;
    private final ProjectLookup lookup;
    private final ProjectAccess access;
    private final CurrentUserContext currentUser;
    private final ActivityLogger activityLogger;
    private final MemberDirectory memberDirectory;

    MemberTeamService(TeamMemberRepository teamMemberRepository, ProjectLookup lookup, ProjectAccess access,
                      CurrentUserContext currentUser, ActivityLogger activityLogger,
                      MemberDirectory memberDirectory) {
        this.teamMemberRepository = teamMemberRepository;
        this.lookup = lookup;
        this.access = access;
        this.currentUser = currentUser;
        this.activityLogger = activityLogger;
        this.memberDirectory = memberDirectory;
    }

    /**
     * Puts an active member of the organization on the target team, bringing back a removed membership
     * if there is one, and takes them off the source team when one is given. Both happen or neither.
     * Only administrators may do this.
     */
    @Transactional
    public TeamMemberResponse move(Long userId, MemberTeamRequest request) {
        access.requireAdmin();
        Long orgId = currentUser.orgId();

        // Teams are locked in the order of their ids, so that two moves cannot wait for each other.
        Long fromId = request.fromTeamId();
        Team to;
        Team from = null;
        if (fromId == null || fromId.equals(request.toTeamId())) {
            to = lookup.teamForUpdate(request.toTeamId());
        } else if (fromId < request.toTeamId()) {
            from = lookup.teamForUpdate(fromId);
            to = lookup.teamForUpdate(request.toTeamId());
        } else {
            to = lookup.teamForUpdate(request.toTeamId());
            from = lookup.teamForUpdate(fromId);
        }

        // Checked while the teams are locked, so that a removal running at the same time is seen.
        access.requireOrgMember(userId);

        TeamMember leaving = null;
        if (fromId != null) {
            leaving = teamMemberRepository
                    .findByTeamIdAndUserIdAndTeamProductOrgId(fromId, userId, orgId)
                    .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E015));
        }

        Optional<TeamMember> earlier = teamMemberRepository.findIncludingRemoved(to.getId(), userId, orgId);
        if (earlier.filter(member -> !member.isDeleted()).isPresent()) {
            throw new ResourceAlreadyExistException(ErrorMessages.E017);
        }
        TeamMember joining = earlier.orElseGet(() -> {
            TeamMember created = new TeamMember();
            created.setTeam(to);
            created.setUserId(userId);
            return created;
        });
        joining.setDeleted(false);
        joining.setRole(TeamRole.MEMBER);
        teamMemberRepository.saveAndFlush(joining);
        if (leaving != null) {
            leaving.setDeleted(true);
        }

        activityLogger.log(ProjectActivityAction.MEMBER_MOVED, "user " + userId
                + (from == null ? "" : ", from team " + from.getId()) + ", to team " + to.getId());
        return ProjectMapper.toResponse(joining, memberDirectory.contacts(List.of(userId)).get(userId));
    }
}
