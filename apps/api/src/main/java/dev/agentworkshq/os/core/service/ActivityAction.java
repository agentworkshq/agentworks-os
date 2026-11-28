package dev.agentworkshq.os.core.service;

/** Everything that can appear in the activity log. Modules add their actions here. */
public enum ActivityAction {
    SIGNUP,
    LOGIN_SUCCESS,
    LOGIN_FAILED,
    LOGOUT
}
