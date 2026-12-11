package dev.agentworkshq.os.projects.repository;

import dev.agentworkshq.os.projects.entity.GoalStatus;
import java.time.LocalDate;

/**
 * What it takes to tell how a goal is doing, without loading the goal: its status and dates and the counts
 * of its tasks. Deleted tasks are not counted.
 */
public record GoalFigures(Long goalId, GoalStatus status, LocalDate startDate, LocalDate dueDate, long total,
                          long done, long inProgress, long overdue) {}
