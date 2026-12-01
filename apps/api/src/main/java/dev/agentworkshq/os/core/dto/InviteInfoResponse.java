package dev.agentworkshq.os.core.dto;

import dev.agentworkshq.os.core.service.Role;

/**
 * What the holder of an invite link may know about it.
 *
 * @param hasActiveOrganization whether the invited address already belongs to an organization, in which
 *                              case accepting fails
 */
public record InviteInfoResponse(String email, String orgName, Role role, boolean userExists,
                                 boolean hasActiveOrganization) {}
