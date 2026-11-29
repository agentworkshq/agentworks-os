package dev.agentworkshq.os.projects.dto;

import dev.agentworkshq.os.projects.entity.TeamRole;
import java.time.Instant;

public record TeamMemberResponse(Long id, Long teamId, Long userId, TeamRole role, Instant createdOn) {}
