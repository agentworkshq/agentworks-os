package dev.agentworkshq.os.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.agentworkshq.os.ai.FakeGroq;
import dev.agentworkshq.os.ai.dto.AiRequest;
import dev.agentworkshq.os.ai.dto.AiResponse;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.BaseException;
import dev.agentworkshq.os.shared.exception.RetryAfterException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class GroqProviderTest {

    private final FakeGroq fake = FakeGroq.get();
    private final AiRequest request = new AiRequest("system", "user", false, 100);
    private GroqProvider provider;

    @BeforeEach
    void setUp() {
        fake.reset();
        provider = new GroqProvider(new AiProperties(
                new AiProperties.Groq(FakeGroq.KEY, "test-model", fake.baseUrl()), 1, 8000, 800, 200, true),
                JsonMapper.builder().build());
    }

    @Test
    void aGoodAnswerGivesTheTextAndTheTokenCounts() {
        AiResponse response = provider.complete(request);

        assertThat(response.text()).isEqualTo("pong");
        assertThat(response.inputTokens()).isEqualTo(12);
        assertThat(response.outputTokens()).isEqualTo(3);
    }

    @Test
    void tokenCountsAreEmptyWhenTheProviderLeavesThemOut() {
        fake.reply(200, "{\"choices\": [{\"message\": {\"content\": \"hi\"}}]}");

        AiResponse response = provider.complete(request);

        assertThat(response.inputTokens()).isNull();
        assertThat(response.outputTokens()).isNull();
    }

    @Test
    void theRequestCarriesTheModelTheKeyAndTheJsonFlag() {
        provider.complete(new AiRequest("system", "user", true, 55));

        FakeGroq.Received sent = fake.received().get(0);
        assertThat(sent.path()).isEqualTo("/openai/v1/chat/completions");
        assertThat(sent.authorization()).isEqualTo("Bearer " + FakeGroq.KEY);
        assertThat(sent.body()).contains("\"model\":\"test-model\"").contains("\"max_completion_tokens\":55")
                .contains("\"response_format\":{\"type\":\"json_object\"}");
    }

    @Test
    void refusedCredentialsAreASetupProblem() {
        for (int status : new int[] {401, 403, 404}) {
            fake.reply(status, "{\"error\": \"" + FakeGroq.PROVIDER_TEXT + "\"}");
            assertFails(ErrorMessages.E049);
        }
    }

    @Test
    void aBusyProviderGivesARetryHintFromItsHeaderOrADefault() {
        fake.header("Retry-After", "7");
        fake.reply(429, "{\"error\": \"" + FakeGroq.PROVIDER_TEXT + "\"}");

        assertThatThrownBy(() -> provider.complete(request))
                .isInstanceOfSatisfying(RetryAfterException.class, e -> {
                    assertThat(e.getErrorMessage()).isEqualTo(ErrorMessages.E050);
                    assertThat(e.getRetryAfterSeconds()).isEqualTo(7);
                    assertThat(e.getMessage()).contains("7 seconds").doesNotContain(FakeGroq.PROVIDER_TEXT);
                });

        fake.header("Retry-After", "soon");
        assertThatThrownBy(() -> provider.complete(request))
                .isInstanceOfSatisfying(RetryAfterException.class,
                        e -> assertThat(e.getRetryAfterSeconds()).isEqualTo(30));
    }

    @Test
    void serverErrorsAndSlowAnswersAreUnavailable() {
        fake.reply(500, FakeGroq.PROVIDER_TEXT);
        assertFails(ErrorMessages.E051);
        fake.reply(503, FakeGroq.PROVIDER_TEXT);
        assertFails(ErrorMessages.E051);

        fake.reset();
        fake.delay(2500);
        assertFails(ErrorMessages.E051);
    }

    @Test
    void emptyOrMalformedAnswersAreUnusable() {
        for (String body : new String[] {"not json " + FakeGroq.PROVIDER_TEXT, "", "{}", "{\"choices\": []}",
                "{\"choices\": [{\"message\": {\"content\": \"  \"}}]}",
                "{\"choices\": [{\"message\": {\"content\": null}}]}"}) {
            fake.reply(200, body);
            assertFails(ErrorMessages.E052);
        }
    }

    @Test
    void otherRefusalsAreUnusableToo() {
        fake.reply(400, FakeGroq.PROVIDER_TEXT);

        assertFails(ErrorMessages.E052);
    }

    private void assertFails(ErrorMessages expected) {
        assertThatThrownBy(() -> provider.complete(request))
                .isInstanceOfSatisfying(BaseException.class, e -> {
                    assertThat(e.getErrorMessage()).isEqualTo(expected);
                    assertThat(e.getMessage()).doesNotContain(FakeGroq.PROVIDER_TEXT).doesNotContain(FakeGroq.KEY);
                    assertThat(e.getCause()).isNull();
                });
    }
}
