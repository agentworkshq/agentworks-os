package dev.agentworkshq.os.projects.dto;

/**
 * {@code goalCountsTruncated} is true when the organization has more active goals than the dashboard
 * reads, so that {@code activeGoals} and {@code atRiskGoals} cover only the first ones.
 */
public record DashboardMetadata(boolean goalCountsTruncated) {}
