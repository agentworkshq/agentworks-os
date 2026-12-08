package dev.agentworkshq.os.core;

import static org.assertj.core.api.Assertions.assertThat;

import dev.agentworkshq.os.HttpTestSupport;
import dev.agentworkshq.os.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "management.health.mail.enabled=false",
        "app.base-url=https://app.example.test",
        "app.session-cookie-secure=false"})
@Import(TestcontainersConfiguration.class)
class CookieOverrideTest extends HttpTestSupport {

    @Test
    void theSettingOverridesWhatTheAddressSays() throws Exception {
        assertCookiesSecure(false, "one@example.com");
    }
}
