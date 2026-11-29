package dev.agentworkshq.os.projects.entity;

/**
 * How a person is listed inside a team. It grants no rights: who may manage the members is decided by
 * the organization role and the team's lead.
 */
public enum TeamRole {
    LEAD,
    MEMBER
}
