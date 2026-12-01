package dev.agentworkshq.os.core.dto;

import dev.agentworkshq.os.core.service.Role;
import jakarta.validation.constraints.NotNull;

public record RoleChangeRequest(@NotNull Role role) {}
