package dev.agentworkshq.os.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.ApiTestSupport;
import dev.agentworkshq.os.TestcontainersConfiguration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

// The key is set but the model is not: AI needs both.
@SpringBootTest(properties = {
        "app.ai.groq.api-key=" + FakeGroq.KEY,
        "app.ai.groq.model="})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AiDisabledApiTest extends ApiTestSupport {

    @DynamicPropertySource
    static void provider(DynamicPropertyRegistry registry) {
        registry.add("app.ai.groq.base-url", () -> FakeGroq.get().baseUrl());
    }

    @BeforeEach
    void resetProvider() {
        FakeGroq.get().reset();
    }

    @Test
    void statusSaysAiIsOffAndTheRestOfTheAppWorks() throws Exception {
        MockHttpSession admin = signUp("admin@example.com", "Acme");

        read(admin, "/api/ai/status")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(false))
                .andExpect(jsonPath("$.data.model").value(nullValue()))
                .andExpect(jsonPath("$.data.remainingCallsToday").value(nullValue()));
        read(admin, "/api/auth/me").andExpect(status().isOk());
    }

    @Test
    void pingAnswersThatAiIsNotConfiguredAndSendsNothing() throws Exception {
        MockHttpSession admin = signUp("admin@example.com", "Acme");

        assertError(send(admin, post("/api/ai/ping"), null), 404, "E048", "/api/ai/ping")
                .andExpect(jsonPath("$.message").value("AI is not configured"));

        assertThat(FakeGroq.get().received()).isEmpty();
        assertThat(actions()).doesNotContain("AI_USED");
    }

    @Test
    void theGatewayRefusesEveryFeatureTheSameWay() throws Exception {
        MockHttpSession admin = signUp("admin@example.com", "Acme");

        assertError(send(admin, post("/api/test/ai/run"), body("feature", "task-summary",
                "instructions", "Summarize.", "blocks", List.of(Map.of("label", "notes", "text", "x")),
                "json", false)), 404, "E048", "/api/test/ai/run");

        assertThat(FakeGroq.get().received()).isEmpty();
    }
}
