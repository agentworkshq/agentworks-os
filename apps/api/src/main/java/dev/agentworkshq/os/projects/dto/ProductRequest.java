package dev.agentworkshq.os.projects.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Used to create a product and to replace its details. */
public record ProductRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 2000) String description
) {}
