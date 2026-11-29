package dev.agentworkshq.os.core.service;

/**
 * The caller of the current request. Part of the public interface of the core module.
 *
 * <p>Every method throws {@code UnauthorizedException} when nobody is logged in.
 */
public interface CurrentUserContext {

    Long userId();

    Long orgId();

    /** Read from the database, so a changed role applies immediately. */
    Role role();

    /** Whether the user is an active member of the caller's organization. */
    boolean isOrgMember(Long userId);
}
