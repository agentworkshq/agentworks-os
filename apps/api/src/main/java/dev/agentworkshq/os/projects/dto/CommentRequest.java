package dev.agentworkshq.os.projects.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Used to write a comment and to replace its text. Surrounding white space is dropped before the length is checked. */
public record CommentRequest(
        @NotBlank @Size(max = 4000) String body
) {

    public CommentRequest {
        body = body == null ? null : body.strip();
    }
}
