package dev.agentworkshq.os.projects.dto;

import dev.agentworkshq.os.projects.entity.GoalHealth;
import dev.agentworkshq.os.projects.entity.GoalStatus;
import java.time.Instant;
import java.time.LocalDate;

/** {@code productName} is the name of the goal's product. The owner is {@code null} for a goal without one. Its name is {@code null} once the person left the organization. */
public record GoalResponse(
        Long id,
        Long productId,
        String productName,
        String title,
        String description,
        GoalStatus status,
        Owner owner,
        LocalDate startDate,
        LocalDate dueDate,
        GoalProgress progress,
        GoalHealth health,
        Instant createdOn,
        Instant updatedOn
) {

    /** {@code active} is false for someone who was deactivated or removed after becoming the owner. */
    public record Owner(Long id, String name, boolean active) {}
}
