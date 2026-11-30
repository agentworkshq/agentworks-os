package dev.agentworkshq.os.core.dto;

import dev.agentworkshq.os.core.service.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateInviteRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotNull Role role,
        Long teamId
) {

    // Keeps personal data out of any log that prints the request.
    @Override
    public String toString() {
        return "CreateInviteRequest[redacted]";
    }
}
