package dev.agentworkshq.os.projects.dto;

/**
 * Counts for the dashboard of one organization. Deleted products, teams, goals and tasks are not counted.
 * A task is open until it is done, and overdue when it is open and its due date (UTC) has passed.
 * {@code myOpenTasks} counts the open tasks assigned to the caller. {@code activeGoals} counts the goals
 * that are neither achieved nor archived, and {@code atRiskGoals} those of them whose health is AT_RISK.
 */
public record DashboardSummaryResponse(long products, long teams, long activeMembers, long pendingInvites,
                                       long openTasks, long overdueTasks, long myOpenTasks, long activeGoals,
                                       long atRiskGoals) {}
