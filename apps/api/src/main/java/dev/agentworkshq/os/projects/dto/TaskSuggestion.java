package dev.agentworkshq.os.projects.dto;

import dev.agentworkshq.os.projects.entity.TaskPriority;

/** A task the AI proposes. Nothing is stored: the user creates the task with the usual endpoint. */
public record TaskSuggestion(String title, String description, TaskPriority priority) {}
