package dev.agentworkshq.os.projects.dto;

import dev.agentworkshq.os.projects.entity.TeamRole;
import jakarta.validation.constraints.NotNull;

/** A missing role means an ordinary member. */
public record TeamMemberRequest(@NotNull Long userId, TeamRole role) {}
