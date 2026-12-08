package dev.agentworkshq.os.core.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ForgotPasswordRequest(@NotBlank @Email @Size(max = 254) String email) {

    // Keeps the address out of any log that prints the request.
    @Override
    public String toString() {
        return "ForgotPasswordRequest[redacted]";
    }
}
