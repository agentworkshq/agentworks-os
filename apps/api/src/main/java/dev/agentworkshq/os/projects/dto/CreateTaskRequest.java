package dev.agentworkshq.os.projects.dto;

import dev.agentworkshq.os.projects.entity.TaskPriority;
import dev.agentworkshq.os.projects.entity.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * The status defaults to TODO and the priority to MEDIUM. The reporter is always the caller. The goal,
 * when given, must be an unarchived goal of the same product.
 */
public record CreateTaskRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 10000) String description,
        TaskStatus status,
        TaskPriority priority,
        Long assigneeId,
        Long teamId,
        Long goalId,
        LocalDate dueDate
) {}
