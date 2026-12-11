package dev.agentworkshq.os.projects.dto;

/**
 * @param inputTruncated true when some of the goal's text or tasks were not sent to the AI
 * @param droppedDuplicates true when suggestions were removed because a task or another suggestion had the title
 */
public record TaskSuggestionsMetadata(boolean inputTruncated, boolean droppedDuplicates) {}
