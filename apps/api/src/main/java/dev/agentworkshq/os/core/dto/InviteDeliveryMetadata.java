package dev.agentworkshq.os.core.dto;

/** Tells whether the invite mail could be handed to the mail server. */
public record InviteDeliveryMetadata(boolean emailSent) {}
