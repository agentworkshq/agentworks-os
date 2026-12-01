package dev.agentworkshq.os.core.service;

import java.io.Serializable;

/**
 * The principal kept in the session. It holds the user only: the organization is read from the
 * database on every request, so a change of membership applies immediately.
 */
public record AuthenticatedUser(Long userId) implements Serializable {
}
