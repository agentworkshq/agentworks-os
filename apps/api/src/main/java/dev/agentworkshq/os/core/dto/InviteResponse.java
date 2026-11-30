package dev.agentworkshq.os.core.dto;

import dev.agentworkshq.os.core.service.InviteStatus;
import dev.agentworkshq.os.core.service.Role;
import java.time.Instant;

public record InviteResponse(
        Long id,
        String email,
        Role role,
        Long teamId,
        InviteStatus status,
        Long invitedBy,
        Instant expiresAt,
        Instant acceptedAt,
        Instant createdOn
) {}
