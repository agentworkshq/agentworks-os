package dev.agentworkshq.os.core.service;

/**
 * Someone was removed from an organization. Part of the public interface of the core module. Published
 * inside the removing transaction, so listeners should run after the commit.
 */
public record MemberRemoved(Long orgId, Long userId) {}
