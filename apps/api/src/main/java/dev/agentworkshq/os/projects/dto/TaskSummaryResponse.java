package dev.agentworkshq.os.projects.dto;

import java.util.List;

/** A summary of one task written by the AI. It is shown to the reader and never stored. */
public record TaskSummaryResponse(String summary, List<String> openQuestions, List<String> nextSteps) {}
