package dev.agentworkshq.os.projects.dto;

/** Counts for the dashboard of one organization. Deleted products and teams are not counted. */
public record DashboardSummaryResponse(long products, long teams, long activeMembers, long pendingInvites) {}
