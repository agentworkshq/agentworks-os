package dev.agentworkshq.os.core;

import static org.assertj.core.api.Assertions.assertThat;

import dev.agentworkshq.os.HttpTestSupport;
import dev.agentworkshq.os.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "management.health.mail.enabled=false",
        "app.api-docs-enabled=false"})
@Import(TestcontainersConfiguration.class)
class DisabledApiDocsTest extends HttpTestSupport {

    @Test
    void theDocumentationAddressesAreNotFound() throws Exception {
        for (String path : new String[] {"/api/v3/api-docs", "/api/v3/api-docs.yaml",
                "/api/v3/api-docs/swagger-config", "/api/swagger-ui.html", "/api/swagger-ui/index.html"}) {
            var response = get(path);
            assertThat(response.statusCode()).as(path).isEqualTo(404);
            assertThat(response.body()).as(path).contains("\"errorCode\":\"E001\"");
        }
        assertThat(get("/api/actuator/health").statusCode()).isEqualTo(200);
    }
}
