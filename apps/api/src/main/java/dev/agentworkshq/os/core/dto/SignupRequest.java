package dev.agentworkshq.os.core.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignupRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 8, message = "must be at least 8 characters") @MaxBytes(72) String password,
        @NotBlank @Size(max = 100) String orgName
) {

    // Keeps personal data and the password out of any log that prints the request.
    @Override
    public String toString() {
        return "SignupRequest[redacted]";
    }
}
