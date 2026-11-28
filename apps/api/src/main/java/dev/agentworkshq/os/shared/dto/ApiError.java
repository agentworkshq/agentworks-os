package dev.agentworkshq.os.shared.dto;

/** A problem with one field or parameter of a request. */
public record ApiError(String field, String message) {}
