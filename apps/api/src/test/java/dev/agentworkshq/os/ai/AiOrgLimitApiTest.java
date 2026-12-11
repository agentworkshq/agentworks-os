package dev.agentworkshq.os.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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
import org.springframework.test.web.servlet.ResultActions;

// Three calls per organization and day, and plenty for each user.
@SpringBootTest(properties = {
        "app.ai.groq.api-key=" + FakeGroq.KEY,
        "app.ai.groq.model=test-model",
        "app.rate-limit.ai=1000",
        "app.ai.daily-limit-per-org=3"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AiOrgLimitApiTest extends ApiTestSupport {

    @DynamicPropertySource
    static void provider(DynamicPropertyRegistry registry) {
        registry.add("app.ai.groq.base-url", () -> FakeGroq.get().baseUrl());
    }

    @BeforeEach
    void resetProvider() {
        FakeGroq.get().reset();
    }

    @Test
    void callsBeyondTheDailyLimitAre429WithARetryHintForThatOrganizationOnly() throws Exception {
        MockHttpSession acme = signUp("acme@example.com", "Acme");
        MockHttpSession other = signUp("other@example.com", "Other");

        pingTimes(acme, 3);
        ResultActions refused = send(acme, post("/api/ai/ping"), null);
        assertError(refused, 429, "E055", "/api/ai/ping");
        long retryAfter = Long.parseLong(refused.andReturn().getResponse().getHeader("Retry-After"));
        assertThat(retryAfter).isBetween(1L, 86_400L);
        assertThat(FakeGroq.get().received()).hasSize(3);

        send(other, post("/api/ai/ping"), null).andExpect(status().isOk());
        read(acme, "/api/ai/status").andExpect(jsonPath("$.data.remainingCallsToday").value(0));
        read(other, "/api/ai/status").andExpect(jsonPath("$.data.remainingCallsToday").value(2));
    }

    private void pingTimes(MockHttpSession session, int calls) throws Exception {
        for (int i = 0; i < calls; i++) {
            send(session, post("/api/ai/ping"), null).andExpect(status().isOk());
        }
    }
}
