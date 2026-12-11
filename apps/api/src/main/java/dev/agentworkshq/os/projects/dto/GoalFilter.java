package dev.agentworkshq.os.projects.dto;

import dev.agentworkshq.os.projects.entity.GoalHealth;
import dev.agentworkshq.os.projects.entity.GoalStatus;

/** Every field is optional; the given ones all have to match. */
public record GoalFilter(GoalStatus status, Long ownerId, GoalHealth health) {}
