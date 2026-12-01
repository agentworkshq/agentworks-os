package dev.agentworkshq.os.core.dto;

import dev.agentworkshq.os.core.service.Role;

/** The organization and role are {@code null} for someone without an active membership. */
public record MeResponse(UserResponse user, OrganizationResponse organization, Role role) {}
