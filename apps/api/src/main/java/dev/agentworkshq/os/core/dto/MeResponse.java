package dev.agentworkshq.os.core.dto;

import dev.agentworkshq.os.core.service.Role;

public record MeResponse(UserResponse user, OrganizationResponse organization, Role role) {}
