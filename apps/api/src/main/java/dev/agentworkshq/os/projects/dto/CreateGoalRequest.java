package dev.agentworkshq.os.projects.dto;

import dev.agentworkshq.os.projects.entity.GoalStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** The status defaults to ACTIVE. The start date, when both are given, must not be after the due date. */
public record CreateGoalRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 5000) String description,
        GoalStatus status,
        Long ownerId,
        LocalDate startDate,
        LocalDate dueDate
) {}
