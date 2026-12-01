package dev.agentworkshq.os.projects.dto;

import jakarta.validation.constraints.NotNull;

/** Puts a person on {@code toTeamId} and, when {@code fromTeamId} is given, takes them off that team. */
public record MemberTeamRequest(@NotNull Long toTeamId, Long fromTeamId) {}
