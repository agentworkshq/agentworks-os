package dev.agentworkshq.os.projects.dto;

import java.time.Instant;

public record TeamResponse(Long id, Long productId, String name, String description, Long leadUserId,
                           Instant createdOn, Instant updatedOn) {}
