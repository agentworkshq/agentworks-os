package dev.agentworkshq.os.projects.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Used to create a team and to replace its details. A missing lead means the team has none. */
public record TeamRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 2000) String description,
        Long leadUserId
) {}
