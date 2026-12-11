package dev.agentworkshq.os.ai.dto;

/**
 * Whether AI can be used.
 *
 * @param enabled             true when a key and a model are configured
 * @param model               the model name; {@code null} unless the caller is an administrator
 * @param remainingCallsToday the calls the organization has left today (UTC); {@code null} unless the caller is
 *                            an administrator and AI is enabled
 */
public record AiStatusResponse(boolean enabled, String model, Integer remainingCallsToday) {}
