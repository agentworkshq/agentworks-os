package dev.agentworkshq.os.core.service;

/** Counts about an organization's people. Part of the public interface of the core module. */
public interface OrgStats {

    /** Members whose membership and account are both active. */
    long activeMembers(Long orgId);

    /** Invites that were sent and are neither accepted, revoked nor expired. */
    long pendingInvites(Long orgId);
}
