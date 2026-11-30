package dev.agentworkshq.os.core.service;

/**
 * Someone joined an organization through an invite. Part of the public interface of the core module.
 * Published inside the accepting transaction, so listeners that need the membership to be stored
 * should run after the commit.
 *
 * @param teamId the team named in the invite, or {@code null}
 */
public record InviteAccepted(Long orgId, Long userId, Long teamId) {}
