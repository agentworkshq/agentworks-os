package dev.agentworkshq.os.core;

import static org.assertj.core.api.Assertions.assertThat;

import dev.agentworkshq.os.HttpTestSupport;
import dev.agentworkshq.os.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "management.health.mail.enabled=false",
        "app.trust-proxy-headers=true",
        "app.rate-limit.signup=1"})
@Import(TestcontainersConfiguration.class)
class TrustedProxyHeadersTest extends HttpTestSupport {

    @Test
    void forwardedHeadersGiveTheClientAddressAndTheScheme() throws Exception {
        assertCookiesSecure(true, "one@example.com",
                "X-Forwarded-For", "203.0.113.1", "X-Forwarded-Proto", "https");

        assertThat(post("/api/auth/signup", signup("two@example.com"), "X-Forwarded-For", "203.0.113.2")
                .statusCode()).isEqualTo(201);
        // An address the client puts in front of the one the proxy added does not count.
        assertThat(post("/api/auth/signup", signup("three@example.com"),
                "X-Forwarded-For", "198.51.100.9, 203.0.113.2").statusCode()).isEqualTo(429);
    }
}
