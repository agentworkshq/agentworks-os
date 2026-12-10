package dev.agentworkshq.os.projects.dto;

import dev.agentworkshq.os.projects.entity.TaskStatus;
import jakarta.validation.constraints.NotNull;

/** The position counts from 0. A position before the first or after the last is moved to the nearest end. */
public record MoveTaskRequest(
        @NotNull TaskStatus status,
        @NotNull Integer position
) {}
