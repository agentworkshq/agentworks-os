package dev.agentworkshq.os.projects.dto;

/** @param inputTruncated true when some of the text was not sent to the AI because it was too long */
public record AiInputMetadata(boolean inputTruncated) {}
