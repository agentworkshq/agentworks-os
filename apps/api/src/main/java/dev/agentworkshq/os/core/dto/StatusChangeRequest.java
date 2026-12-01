package dev.agentworkshq.os.core.dto;

import jakarta.validation.constraints.NotNull;

/** Whether the membership should be active. The user's account is not touched. */
public record StatusChangeRequest(@NotNull Boolean active) {}
