package dev.agentworkshq.os.projects.repository;

/** The tasks of one goal counted by what they say about its progress. Deleted tasks are not counted. */
public record GoalTaskCounts(Long goalId, long total, long done, long inProgress, long overdue) {}
