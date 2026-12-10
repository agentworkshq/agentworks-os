package dev.agentworkshq.os.projects.dto;

/** The number of tasks returned. {@code truncated} is true when the product has more tasks than the board returns. */
public record BoardMetadata(int itemCount, int limit, boolean truncated) {}
