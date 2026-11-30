package dev.agentworkshq.os.core.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The name and password are only needed by someone who has no account yet. */
public record AcceptInviteRequest(
        @NotBlank @Size(max = 100) String token,
        @Size(max = 100) String name,
        @Size(min = 8, message = "must be at least 8 characters") @MaxBytes(72) String password
) {

    // Keeps the token and the password out of any log that prints the request.
    @Override
    public String toString() {
        return "AcceptInviteRequest[redacted]";
    }
}
