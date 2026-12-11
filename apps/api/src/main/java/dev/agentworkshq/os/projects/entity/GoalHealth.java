package dev.agentworkshq.os.projects.entity;

/** How a goal is doing. Computed from its status, dates and tasks whenever it is read, never stored. */
public enum GoalHealth {
    ACHIEVED,
    ARCHIVED,
    OVERDUE,
    AT_RISK,
    NOT_STARTED,
    ON_TRACK
}
