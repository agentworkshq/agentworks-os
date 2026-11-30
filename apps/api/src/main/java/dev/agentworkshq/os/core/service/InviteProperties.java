package dev.agentworkshq.os.core.service;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Settings of invites.
 *
 * @param expiryDays how long an invite link works
 */
@Validated
@ConfigurationProperties("app.invite")
record InviteProperties(@Min(1) @Max(365) int expiryDays) {
}
