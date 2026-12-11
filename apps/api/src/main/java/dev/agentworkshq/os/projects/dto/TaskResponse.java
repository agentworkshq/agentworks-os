package dev.agentworkshq.os.projects.dto;

import dev.agentworkshq.os.projects.entity.TaskPriority;
import dev.agentworkshq.os.projects.entity.TaskStatus;
import java.time.Instant;
import java.time.LocalDate;

/** The names are {@code null} for people who are not (or no longer) in the organization. */
public record TaskResponse(
        Long id,
        String title,
        String description,
        TaskStatus status,
        TaskPriority priority,
        Assignee assignee,
        Reporter reporter,
        Long productId,
        String productName,
        Team team,
        Goal goal,
        LocalDate dueDate,
        boolean overdue,
        int position,
        Instant createdOn,
        Instant updatedOn
) {

    /** {@code active} is false for someone who was deactivated or removed after being assigned. */
    public record Assignee(Long id, String name, boolean active) {}

    public record Reporter(Long id, String name) {}

    public record Team(Long id, String name) {}

    /** The goal the task counts towards, or {@code null} for a task without one. */
    public record Goal(Long id, String title) {}
}
