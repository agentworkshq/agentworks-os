package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.ActivityLogger;
import dev.agentworkshq.os.core.service.CurrentUserContext;
import dev.agentworkshq.os.projects.dto.TeamRequest;
import dev.agentworkshq.os.projects.dto.TeamResponse;
import dev.agentworkshq.os.projects.entity.Product;
import dev.agentworkshq.os.projects.entity.Team;
import dev.agentworkshq.os.projects.repository.TeamMemberRepository;
import dev.agentworkshq.os.projects.repository.TeamRepository;
import java.util.Objects;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeamService {

    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final ProjectLookup lookup;
    private final ProjectAccess access;
    private final CurrentUserContext currentUser;
    private final ActivityLogger activityLogger;

    TeamService(TeamRepository teamRepository, TeamMemberRepository teamMemberRepository, ProjectLookup lookup,
                ProjectAccess access, CurrentUserContext currentUser, ActivityLogger activityLogger) {
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.lookup = lookup;
        this.access = access;
        this.currentUser = currentUser;
        this.activityLogger = activityLogger;
    }

    @Transactional(readOnly = true)
    public Page<TeamResponse> list(Long productId, Pageable pageable) {
        Product product = lookup.product(productId);
        return teamRepository.findByProductIdAndProductOrgId(product.getId(), currentUser.orgId(), pageable)
                .map(ProjectMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public TeamResponse get(Long id) {
        return ProjectMapper.toResponse(lookup.team(id));
    }

    @Transactional
    public TeamResponse create(Long productId, TeamRequest request) {
        // The lock keeps the product from being deleted while the team is added to it.
        Product product = lookup.productForUpdate(productId);
        access.requireAdmin();
        Team team = new Team();
        team.setProduct(product);
        apply(request, team);
        teamRepository.save(team);
        log(ProjectActivityAction.TEAM_CREATED, team);
        return ProjectMapper.toResponse(team);
    }

    @Transactional
    public TeamResponse update(Long id, TeamRequest request) {
        Team team = lookup.teamForUpdate(id);
        access.requireAdmin();
        apply(request, team);
        // Written now, so that the response carries the new update time.
        teamRepository.flush();
        log(ProjectActivityAction.TEAM_UPDATED, team);
        return ProjectMapper.toResponse(team);
    }

    /** Marks the team and its memberships as deleted. */
    @Transactional
    public void delete(Long id) {
        Team team = lookup.teamForUpdate(id);
        access.requireAdmin();
        teamMemberRepository.findByTeamIdAndTeamProductOrgId(team.getId(), currentUser.orgId())
                .forEach(member -> member.setDeleted(true));
        team.setDeleted(true);
        log(ProjectActivityAction.TEAM_DELETED, team);
    }

    private void apply(TeamRequest request, Team team) {
        // An unchanged lead is not checked again, so a team stays editable after its lead has left.
        Long leadUserId = request.leadUserId();
        if (leadUserId != null && !Objects.equals(leadUserId, team.getLeadUserId())) {
            access.requireOrgMember(leadUserId);
        }
        team.setLeadUserId(leadUserId);
        team.setName(request.name().strip());
        team.setDescription(ProjectMapper.optionalText(request.description()));
    }

    private void log(ProjectActivityAction action, Team team) {
        activityLogger.log(action, "team " + team.getId());
    }
}
