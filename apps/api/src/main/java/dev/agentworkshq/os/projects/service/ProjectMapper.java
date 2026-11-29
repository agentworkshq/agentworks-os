package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.projects.dto.ProductResponse;
import dev.agentworkshq.os.projects.dto.TeamMemberResponse;
import dev.agentworkshq.os.projects.dto.TeamResponse;
import dev.agentworkshq.os.projects.entity.Product;
import dev.agentworkshq.os.projects.entity.Team;
import dev.agentworkshq.os.projects.entity.TeamMember;

final class ProjectMapper {

    private ProjectMapper() {
    }

    static ProductResponse toResponse(Product product) {
        return new ProductResponse(product.getId(), product.getName(), product.getDescription(),
                product.getCreatedOn(), product.getUpdatedOn());
    }

    // Reading only the id of the product or team does not load it.
    static TeamResponse toResponse(Team team) {
        return new TeamResponse(team.getId(), team.getProduct().getId(), team.getName(), team.getDescription(),
                team.getLeadUserId(), team.getCreatedOn(), team.getUpdatedOn());
    }

    static TeamMemberResponse toResponse(TeamMember member) {
        return new TeamMemberResponse(member.getId(), member.getTeam().getId(), member.getUserId(),
                member.getRole(), member.getCreatedOn());
    }

    /** Trims optional text and treats an empty one as absent. */
    static String optionalText(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
