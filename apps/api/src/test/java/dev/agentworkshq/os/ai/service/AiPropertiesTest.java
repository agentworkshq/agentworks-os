package dev.agentworkshq.os.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AiPropertiesTest {

    private static AiProperties with(String key, String model, String baseUrl) {
        return new AiProperties(new AiProperties.Groq(key, model, baseUrl), 30, 8000, 800, 200, false);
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

    @Test
    void anHttpsAddressWithAHostIsAccepted() {
        assertThat(with("k", "m", null).baseUrlProblems()).isEmpty();
        assertThat(with("k", "m", "https://proxy.example.com/openai/v1").baseUrlProblems()).isEmpty();
    }

    @Test
    void plainHttpIsRefusedUnlessTheInsecureSettingIsOn() {
        assertThat(with("k", "m", "http://localhost:9/v1").baseUrlProblems()).singleElement()
                .asString().contains("https://");
        AiProperties insecure = new AiProperties(new AiProperties.Groq("k", "m", "http://localhost:9/v1"),
                30, 8000, 800, 200, true);
        assertThat(insecure.baseUrlProblems()).isEmpty();
    }

    @Test
    void anAddressWithCredentialsOrWithoutAHostIsRefusedWithoutPrintingIt() {
        String secretUrl = "https://admin:hunter2@proxy.example.com/v1?token=abc123";
        String printed = String.join(" ", with("k", "m", secretUrl).baseUrlProblems());
        assertThat(printed).contains("user name or password").doesNotContain("hunter2").doesNotContain("abc123");

        assertThat(with("k", "m", "https:///v1").baseUrlProblems()).anyMatch(problem -> problem.contains("no host"));
        assertThat(with("k", "m", "not a url at all").baseUrlProblems()).isNotEmpty();
    }

    @Test
    void onlySchemeAndHostAreShownForLogging() {
        AiProperties properties = with("k", "m", "https://user:pw@proxy.example.com:8443/secret/path?key=1");

        assertThat(properties.endpoint()).isEqualTo("https://proxy.example.com");
        assertThat(properties.toString()).doesNotContain("proxy.example.com").doesNotContain("secret/path")
                .doesNotContain("pw");
    }
}
