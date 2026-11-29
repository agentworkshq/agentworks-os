package dev.agentworkshq.os.core.dto;

import dev.agentworkshq.os.core.service.Role;

/** A person of the organization. The id is the user's id. */
public record MemberResponse(Long id, String name, String email, Role role) {}
