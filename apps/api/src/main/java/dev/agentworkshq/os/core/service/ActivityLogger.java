package dev.agentworkshq.os.core.service;

/** Writes to the activity log. Part of the public interface of the core module. */
public interface ActivityLogger {

    /**
     * Records an action of the logged-in user, as part of the surrounding transaction if there is one.
     *
     * @param detail short text or {@code null}; never passwords, tokens or request bodies
     */
    void log(ActivityAction action, String detail);
}
