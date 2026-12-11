package dev.agentworkshq.os.projects.dto;

import dev.agentworkshq.os.projects.entity.GoalStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Replaces the details of a goal. An owner or date left out is cleared. */
public record UpdateGoalRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 5000) String description,
        @NotNull GoalStatus status,
        Long ownerId,
        LocalDate startDate,
        LocalDate dueDate
) {}
