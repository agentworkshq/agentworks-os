package dev.agentworkshq.os.core.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Size(max = 254) String email,
        @NotBlank @MaxBytes(72) String password
) {

    // Keeps personal data and the password out of any log that prints the request.
    @Override
    public String toString() {
        return "LoginRequest[redacted]";
    }
}
