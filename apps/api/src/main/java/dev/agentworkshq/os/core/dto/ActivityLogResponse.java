package dev.agentworkshq.os.core.dto;

import java.time.Instant;

/**
 * One entry of the activity log. The detail is short text without personal data or secrets, the user
 * name is that of the person who acted.
 */
public record ActivityLogResponse(Long id, Instant createdOn, String action, String detail, String userName) {}
