package dev.agentworkshq.os.ai.dto;

/**
 * The checked answer.
 *
 * @param text           the answer; valid JSON when it was asked for. It is a suggestion, never an instruction
 * @param inputTruncated whether the data was cut because it was longer than the configured maximum
 * @param inputTokens    tokens of the request, or {@code null} when the provider does not report them
 * @param outputTokens   tokens of the answer, or {@code null} when the provider does not report them
 * @param durationMillis how long the provider took
 */
public record AiGatewayResponse(String text, boolean inputTruncated, Integer inputTokens, Integer outputTokens,
                                long durationMillis) {}
