package dev.agentworkshq.os.projects.dto;

import dev.agentworkshq.os.projects.entity.TaskPriority;
import dev.agentworkshq.os.projects.entity.TaskStatus;
import java.time.LocalDate;

/** Every field is optional; the given ones all have to match. */
public record TaskFilter(
        TaskStatus status,
        TaskPriority priority,
        Long assigneeId,
        Long teamId,
        Long goalId,
        LocalDate dueBefore,
        Boolean overdue,
        String search
) {}
