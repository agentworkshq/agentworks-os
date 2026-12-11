package dev.agentworkshq.os.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AiPropertiesTest {

    private static AiProperties with(String key, String model, String baseUrl) {
        return new AiProperties(new AiProperties.Groq(key, model, baseUrl), 30, 8000, 800, 200);
    }

    @Test
    void aiIsOnOnlyWhenTheKeyAndTheModelAreBothSet() {
        assertThat(with("key", "model", null).enabled()).isTrue();
        assertThat(with("key", "", null).enabled()).isFalse();
        assertThat(with("", "model", null).enabled()).isFalse();
        assertThat(with("  ", "model", null).enabled()).isFalse();
        assertThat(with(null, null, null).enabled()).isFalse();
    }

    @Test
    void aBlankAddressFallsBackToGroqAndATrailingSlashIsDropped() {
        assertThat(with("k", "m", " ").groq().baseUrl()).isEqualTo("https://api.groq.com/openai/v1");
        assertThat(with("k", "m", "http://localhost:9/v1/").groq().baseUrl()).isEqualTo("http://localhost:9/v1");
    }

    @Test
    void printingTheSettingsMasksTheKey() {
        String printed = with("gsk_very_secret", "some-model", null).toString();

        assertThat(printed).doesNotContain("gsk_very_secret").contains("apiKey=****").contains("some-model");
    }
}
