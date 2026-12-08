package dev.agentworkshq.os.core.service;

import java.io.Serializable;

/**
 * The principal kept in the session. It holds the user only: the organization is read from the
 * database on every request, so a change of membership applies immediately.
 * The password version is the one at login: a later password change ends the session.
 */
public record AuthenticatedUser(Long userId, int passwordVersion) implements Serializable {
}
