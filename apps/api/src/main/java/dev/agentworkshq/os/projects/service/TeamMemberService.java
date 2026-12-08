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
import dev.agentworkshq.os.projects.repository.TeamRepository;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.ResourceAlreadyExistException;
import dev.agentworkshq.os.shared.exception.ResourceNotFoundException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class TeamMemberService {

    private final TeamMemberRepository teamMemberRepository;
    private final TeamRepository teamRepository;
    private final ProjectLookup lookup;
    private final ProjectAccess access;
    private final CurrentUserContext currentUser;
    private final ActivityLogger activityLogger;
    private final MemberDirectory memberDirectory;

    TeamMemberService(TeamMemberRepository teamMemberRepository, TeamRepository teamRepository,
                      ProjectLookup lookup, ProjectAccess access, CurrentUserContext currentUser,
                      ActivityLogger activityLogger, MemberDirectory memberDirectory) {
        this.teamMemberRepository = teamMemberRepository;
        this.teamRepository = teamRepository;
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

    /**
     * Puts someone who joined through an invite on the invited team, in a transaction of its own.
     * Nobody needs to be logged in: the invite is the permission. Nothing happens if the team has
     * been deleted in the meantime or the person is on it already.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void addInvited(Long orgId, Long teamId, Long userId) {
        Optional<Team> team = teamRepository.lockByIdAndOrgId(teamId, orgId);
        if (team.isEmpty()) {
            log.warn("Team {} no longer exists, so user {} was not added to it", teamId, userId);
            return;
        }
        Optional<TeamMember> earlier = teamMemberRepository.findIncludingRemoved(teamId, userId, orgId);
        if (earlier.filter(member -> !member.isDeleted()).isPresent()) {
            return;
        }
        TeamMember member = earlier.orElseGet(() -> newMember(team.get(), userId));
        member.setDeleted(false);
        member.setRole(TeamRole.MEMBER);
        teamMemberRepository.save(member);
    }

    /**
     * Takes someone off every team of the organization and ends their role as lead, as part of the
     * surrounding transaction. Nobody needs to be logged in: it follows from the person having been
     * removed from the organization.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    void removeFromAllTeams(Long orgId, Long userId) {
        // All teams are locked, so that a change running at the same time cannot name the person again.
        teamRepository.lockAllByOrgId(orgId).stream()
                .filter(team -> userId.equals(team.getLeadUserId()))
                .forEach(team -> team.setLeadUserId(null));
        teamMemberRepository.findByUserIdAndTeamProductOrgId(userId, orgId)
                .forEach(member -> member.setDeleted(true));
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
