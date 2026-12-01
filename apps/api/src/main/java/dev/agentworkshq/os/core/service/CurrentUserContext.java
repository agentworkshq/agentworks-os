package dev.agentworkshq.os.core.service;

import java.util.Optional;

/**
 * The caller of the current request. Part of the public interface of the core module.
 *
 * <p>Every method throws {@code UnauthorizedException} when nobody is logged in.
 */
public interface CurrentUserContext {

    Long userId();

    /**
     * The organization the caller is an active member of, read from the database.
     *
     * @throws dev.agentworkshq.os.shared.exception.ForbiddenException when the caller has no active
     *         membership
     */
    Long orgId();

    /** Like {@link #orgId()}, but empty instead of failing for a caller without an active membership. */
    Optional<Long> activeOrgId();

    /** Read from the database, so a changed role applies immediately. Fails like {@link #orgId()}. */
    Role role();

    /** Whether the user is an active member of the caller's organization. */
    boolean isOrgMember(Long userId);
}
