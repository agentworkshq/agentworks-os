package dev.agentworkshq.os.projects.dto;

import dev.agentworkshq.os.projects.entity.TaskPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Replaces the details of a task. Its status and place on the board change only by moving it. A
 * {@code goalId} left out unlinks the task from its goal.
 */
public record UpdateTaskRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 10000) String description,
        @NotNull TaskPriority priority,
        Long assigneeId,
        Long teamId,
        Long goalId,
        LocalDate dueDate
) {}
