package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.ActivityLogger;
import dev.agentworkshq.os.core.service.CurrentUserContext;
import dev.agentworkshq.os.core.service.MemberDirectory;
import dev.agentworkshq.os.projects.dto.TeamMemberRequest;
import dev.agentworkshq.os.projects.dto.TeamMemberResponse;
import dev.agentworkshq.os.projects.entity.Team;
import dev.agentworkshq.os.projects.entity.TeamMember;
import dev.agentworkshq.os.projects.entity.TeamRole;
import dev.agentworkshq.os.projects.repository.TeamMemberRepository;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.ResourceAlreadyExistException;
import dev.agentworkshq.os.shared.exception.ResourceNotFoundException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeamMemberService {

    private final TeamMemberRepository teamMemberRepository;
    private final ProjectLookup lookup;
    private final ProjectAccess access;
    private final CurrentUserContext currentUser;
    private final ActivityLogger activityLogger;
    private final MemberDirectory memberDirectory;

    TeamMemberService(TeamMemberRepository teamMemberRepository, ProjectLookup lookup, ProjectAccess access,
                      CurrentUserContext currentUser, ActivityLogger activityLogger,
                      MemberDirectory memberDirectory) {
        this.teamMemberRepository = teamMemberRepository;
        this.lookup = lookup;
        this.access = access;
        this.currentUser = currentUser;
        this.activityLogger = activityLogger;
        this.memberDirectory = memberDirectory;
    }

    @Transactional(readOnly = true)
    public Page<TeamMemberResponse> list(Long teamId, Pageable pageable) {
        Team team = lookup.team(teamId);
        Page<TeamMember> members = teamMemberRepository.findByTeamIdAndTeamProductOrgId(
                team.getId(), currentUser.orgId(), pageable);
        Map<Long, MemberDirectory.Contact> contacts =
                memberDirectory.contacts(members.map(TeamMember::getUserId).getContent());
        return members.map(member -> ProjectMapper.toResponse(member, contacts.get(member.getUserId())));
    }

    /** Adding someone who was removed earlier brings the old membership back. */
    @Transactional
    public TeamMemberResponse add(Long teamId, TeamMemberRequest request) {
        // The lock makes simultaneous requests for one team wait for each other.
        Team team = lookup.teamForUpdate(teamId);
        access.requireMemberManager(team);
        access.requireOrgMember(request.userId());

        Optional<TeamMember> earlier = teamMemberRepository.findIncludingRemoved(
                team.getId(), request.userId(), currentUser.orgId());
        if (earlier.filter(member -> !member.isDeleted()).isPresent()) {
            throw new ResourceAlreadyExistException(ErrorMessages.E017);
        }
        TeamMember member = earlier.orElseGet(() -> newMember(team, request.userId()));
        member.setDeleted(false);
        member.setRole(Objects.requireNonNullElse(request.role(), TeamRole.MEMBER));
        teamMemberRepository.saveAndFlush(member);

        log(ProjectActivityAction.TEAM_MEMBER_ADDED, team, request.userId());
        return ProjectMapper.toResponse(member,
                memberDirectory.contacts(List.of(request.userId())).get(request.userId()));
    }

    @Transactional
    public void remove(Long teamId, Long userId) {
        Team team = lookup.teamForUpdate(teamId);
        access.requireMemberManager(team);
        TeamMember member = teamMemberRepository
                .findByTeamIdAndUserIdAndTeamProductOrgId(team.getId(), userId, currentUser.orgId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E015));
        member.setDeleted(true);
        log(ProjectActivityAction.TEAM_MEMBER_REMOVED, team, userId);
    }

    private static TeamMember newMember(Team team, Long userId) {
        TeamMember member = new TeamMember();
        member.setTeam(team);
        member.setUserId(userId);
        return member;
    }

    private void log(ProjectActivityAction action, Team team, Long userId) {
        activityLogger.log(action, "team " + team.getId() + ", user " + userId);
    }
}
