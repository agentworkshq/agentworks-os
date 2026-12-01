package dev.agentworkshq.os.core.service;

/** Actions of the core module. */
enum CoreActivityAction implements ActivityAction {
    SIGNUP,
    LOGIN_SUCCESS,
    LOGIN_FAILED,
    LOGOUT,
    INVITE_SENT,
    INVITE_RESENT,
    INVITE_REVOKED,
    INVITE_ACCEPTED,
    MEMBER_ROLE_CHANGED,
    MEMBER_DEACTIVATED,
    MEMBER_REACTIVATED,
    MEMBER_REMOVED
}
