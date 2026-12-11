package dev.agentworkshq.os.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.ApiTestSupport;
import dev.agentworkshq.os.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

// Two calls per user and hour, and plenty for the organization.
@SpringBootTest(properties = {
        "app.ai.groq.api-key=" + FakeGroq.KEY,
        "app.ai.groq.model=test-model",
        "app.rate-limit.window=1h",
        "app.rate-limit.ai=2",
        "app.ai.daily-limit-per-org=1000"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AiUserLimitApiTest extends ApiTestSupport {

    @DynamicPropertySource
    static void provider(DynamicPropertyRegistry registry) {
        registry.add("app.ai.groq.base-url", () -> FakeGroq.get().baseUrl());
    }

    @BeforeEach
    void resetProvider() {
        FakeGroq.get().reset();
    }

    @Test
    void callsBeyondTheLimitOfAUserAre429ForThatUserOnlyAndNothingIsSent() throws Exception {
        MockHttpSession first = signUp("first@example.com", "Acme");
        addUser("second@example.com", "ADMIN", orgId("Acme"));
        MockHttpSession second = logIn("second@example.com");

        send(first, post("/api/ai/ping"), null).andExpect(status().isOk());
        send(first, post("/api/ai/ping"), null).andExpect(status().isOk());
        assertError(send(first, post("/api/ai/ping"), null), 429, "E054", "/api/ai/ping");

        assertThat(FakeGroq.get().received()).hasSize(2);
        send(second, post("/api/ai/ping"), null).andExpect(status().isOk());
        assertThat(FakeGroq.get().received()).hasSize(3);
        assertThat(jdbc.queryForList("SELECT detail FROM activity_log WHERE action = 'AI_USED'", String.class))
                .hasSize(3);
    }
}
