package dev.agentworkshq.os.core.dto;

import dev.agentworkshq.os.core.service.Role;

/** What the holder of an invite link may know about it. */
public record InviteInfoResponse(String email, String orgName, Role role, boolean userExists) {}
