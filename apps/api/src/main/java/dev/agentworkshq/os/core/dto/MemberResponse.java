package dev.agentworkshq.os.core.dto;

import dev.agentworkshq.os.core.service.Role;

/**
 * A person of the organization.
 *
 * @param active whether the membership is active; an inactive member keeps their place but has no access
 * @param owner  whether this person owns the organization
 */
public record MemberResponse(Long userId, String name, String email, Role role, boolean active,
                             boolean owner) {}
