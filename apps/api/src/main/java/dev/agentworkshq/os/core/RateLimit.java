package dev.agentworkshq.os.core;

/** The limited operations. Each has its own count. */
public enum RateLimit {
    INVITE_CREATE,
    INVITE_ACCEPT,
    INVITE_RESEND,
    /** One invite is sent again at most once a minute. */
    INVITE_RESEND_COOLDOWN,
    LOGIN,
    /** How often failed logins of one account are written to the activity log. */
    LOGIN_FAILURE_LOG,
    SIGNUP,
    FORGOT_PASSWORD,
    RESET_PASSWORD,
    /** Calls to the AI provider by one user, across all features. */
    AI;

    /** Whether callers are told apart by their address even when they are logged in. */
    boolean countsByAddress() {
        return this == LOGIN || this == SIGNUP || this == FORGOT_PASSWORD || this == RESET_PASSWORD;
    }
}
