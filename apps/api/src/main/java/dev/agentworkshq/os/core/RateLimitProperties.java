package dev.agentworkshq.os.core;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * How many requests one caller may make within a time window.
 *
 * @param window       length of the window, except for signup and forgot-password
 * @param inviteCreate invites an administrator may create per window
 * @param inviteAccept attempts to accept an invite per client address and window
 * @param inviteResend invites an administrator may send again per window
 * @param login        login attempts per client address, and per email address, and window
 * @param signup       signup attempts per client address and signup window
 * @param signupWindow length of the signup window
 * @param forgotPassword       requests for a reset link per client address, and per email address, and
 *                             forgot-password window
 * @param forgotPasswordWindow length of the forgot-password window
 * @param resetPassword        attempts to set a new password per client address and window
 * @param ai                   calls to the AI provider per user and window
 */
@Validated
@ConfigurationProperties("app.rate-limit")
record RateLimitProperties(@NotNull Duration window, @Min(1) int inviteCreate, @Min(1) int inviteAccept,
                           @Min(1) int inviteResend, @Min(1) int login, @Min(1) int signup,
                           @NotNull Duration signupWindow, @Min(1) int forgotPassword,
                           @NotNull Duration forgotPasswordWindow, @Min(1) int resetPassword,
                           @Min(1) int ai) {

    private static final Duration RESEND_COOLDOWN = Duration.ofMinutes(1);

    int limitOf(RateLimit limit) {
        return switch (limit) {
            case INVITE_CREATE -> inviteCreate;
            case INVITE_ACCEPT -> inviteAccept;
            case INVITE_RESEND -> inviteResend;
            case LOGIN -> login;
            case SIGNUP -> signup;
            case FORGOT_PASSWORD -> forgotPassword;
            case RESET_PASSWORD -> resetPassword;
            case AI -> ai;
            case INVITE_RESEND_COOLDOWN, LOGIN_FAILURE_LOG -> 1;
        };
    }

    Duration windowOf(RateLimit limit) {
        return switch (limit) {
            case SIGNUP -> signupWindow;
            case FORGOT_PASSWORD -> forgotPasswordWindow;
            case INVITE_RESEND_COOLDOWN -> RESEND_COOLDOWN;
            case INVITE_CREATE, INVITE_ACCEPT, INVITE_RESEND, LOGIN, LOGIN_FAILURE_LOG, RESET_PASSWORD, AI -> window;
        };
    }
}
