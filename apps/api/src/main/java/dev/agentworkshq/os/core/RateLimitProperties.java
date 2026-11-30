package dev.agentworkshq.os.core;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * How many requests one caller may make within a time window.
 *
 * @param window       length of the window
 * @param inviteCreate invites an administrator may create per window
 * @param inviteAccept attempts to accept an invite per client address and window
 */
@Validated
@ConfigurationProperties("app.rate-limit")
record RateLimitProperties(@NotNull Duration window, @Min(1) int inviteCreate, @Min(1) int inviteAccept) {

    int limitOf(RateLimit limit) {
        return switch (limit) {
            case INVITE_CREATE -> inviteCreate;
            case INVITE_ACCEPT -> inviteAccept;
        };
    }
}
