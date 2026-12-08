package dev.agentworkshq.os.core;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings that depend on how the application is published.
 *
 * @param baseUrl             public address of the web app
 * @param sessionCookieSecure whether the cookies are marked Secure, or {@code null} to decide by the
 *                            address
 */
@ConfigurationProperties("app")
record WebProperties(String baseUrl, Boolean sessionCookieSecure) {

    /** {@code null} leaves it to each request: Secure when the request itself came over HTTPS. */
    Boolean secureCookies() {
        if (sessionCookieSecure != null) {
            return sessionCookieSecure;
        }
        return baseUrl.regionMatches(true, 0, "https:", 0, 6) ? Boolean.TRUE : null;
    }
}
