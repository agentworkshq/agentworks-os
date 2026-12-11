package dev.agentworkshq.os.ai.dto;

/** The result of a test call: {@code ok} is true when the provider answered, after {@code latencyMillis}. */
public record AiPingResponse(boolean ok, long latencyMillis) {}
