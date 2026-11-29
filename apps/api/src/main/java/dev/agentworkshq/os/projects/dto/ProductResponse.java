package dev.agentworkshq.os.projects.dto;

import java.time.Instant;

public record ProductResponse(Long id, String name, String description, Instant createdOn, Instant updatedOn) {}
