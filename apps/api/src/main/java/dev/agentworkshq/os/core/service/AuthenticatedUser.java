package dev.agentworkshq.os.core.service;

import java.io.Serializable;

/** The principal kept in the session. It holds identifiers only. */
public record AuthenticatedUser(Long userId, Long orgId) implements Serializable {
}
