package dev.agentworkshq.os.core;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * How many requests one caller may make within a time window.
 *
 * @param window       length of the window, except for signup
 * @param inviteCreate invites an administrator may create per window
 * @param inviteAccept attempts to accept an invite per client address and window
 * @param inviteResend invites an administrator may send again per window
 * @param login        login attempts per client address, and per email address, and window
 * @param signup       signup attempts per client address and signup window
 * @param signupWindow length of the signup window
 */
@Validated
@ConfigurationProperties("app.rate-limit")
record RateLimitProperties(@NotNull Duration window, @Min(1) int inviteCreate, @Min(1) int inviteAccept,
                           @Min(1) int inviteResend, @Min(1) int login, @Min(1) int signup,
                           @NotNull Duration signupWindow) {

    private static final Duration RESEND_COOLDOWN = Duration.ofMinutes(1);

    int limitOf(RateLimit limit) {
        return switch (limit) {
            case INVITE_CREATE -> inviteCreate;
            case INVITE_ACCEPT -> inviteAccept;
            case INVITE_RESEND -> inviteResend;
            case LOGIN -> login;
            case SIGNUP -> signup;
            case INVITE_RESEND_COOLDOWN, LOGIN_FAILURE_LOG -> 1;
        };
    }

    Duration windowOf(RateLimit limit) {
        return switch (limit) {
            case SIGNUP -> signupWindow;
            case INVITE_RESEND_COOLDOWN -> RESEND_COOLDOWN;
            case INVITE_CREATE, INVITE_ACCEPT, INVITE_RESEND, LOGIN, LOGIN_FAILURE_LOG -> window;
        };
    }
}
