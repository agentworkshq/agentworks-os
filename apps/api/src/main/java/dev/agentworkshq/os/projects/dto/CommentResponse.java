package dev.agentworkshq.os.projects.dto;

import java.time.Instant;

/** The author's name is {@code null} for someone who is no longer in the organization. */
public record CommentResponse(
        Long id,
        Long taskId,
        String body,
        Author author,
        Instant createdOn,
        Instant updatedOn,
        boolean edited
) {

    /** {@code active} is false for someone who was deactivated or removed after writing. */
    public record Author(Long id, String name, boolean active) {}
}
