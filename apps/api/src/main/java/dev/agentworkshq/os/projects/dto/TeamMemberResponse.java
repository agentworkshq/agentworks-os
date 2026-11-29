package dev.agentworkshq.os.projects.dto;

import dev.agentworkshq.os.projects.entity.TeamRole;
import java.time.Instant;

/** The name and address are {@code null} when the user is no longer an active member of the organization. */
public record TeamMemberResponse(Long id, Long teamId, Long userId, String userName, String userEmail,
                                 TeamRole role, Instant createdOn) {}
