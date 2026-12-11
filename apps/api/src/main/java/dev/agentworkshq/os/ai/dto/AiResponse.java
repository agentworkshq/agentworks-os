package dev.agentworkshq.os.ai.dto;

/**
 * The answer of a provider.
 *
 * @param text         never empty
 * @param inputTokens  tokens of the request, or {@code null} when the provider does not report them
 * @param outputTokens tokens of the answer, or {@code null} when the provider does not report them
 */
public record AiResponse(String text, Integer inputTokens, Integer outputTokens) {}
