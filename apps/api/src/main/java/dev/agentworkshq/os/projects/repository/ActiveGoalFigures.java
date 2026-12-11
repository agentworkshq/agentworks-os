package dev.agentworkshq.os.projects.repository;

import java.time.LocalDate;

/** The dates and task counts of one active goal, enough to tell how it is doing without loading it. */
public record ActiveGoalFigures(Long goalId, LocalDate startDate, LocalDate dueDate, long total, long done,
                                long inProgress, long overdue) {}
