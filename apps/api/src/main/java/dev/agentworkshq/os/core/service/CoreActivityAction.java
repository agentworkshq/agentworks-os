package dev.agentworkshq.os.core.service;

/** Actions of the core module. */
enum CoreActivityAction implements ActivityAction {
    SIGNUP,
    LOGIN_SUCCESS,
    LOGIN_FAILED,
    LOGOUT
}
