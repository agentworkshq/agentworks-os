package dev.agentworkshq.os.shared.startup;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class ProductionSettingsCheckTest {

    private static MockEnvironment complete() {
        return new MockEnvironment()
                .withProperty("DB_URL", "jdbc:postgresql://db:5432/agentworks")
                .withProperty("DB_USER", "agentworks")
                .withProperty("DB_PASSWORD", "a-long-random-password")
                .withProperty("APP_BASE_URL", "https://os.example.com");
    }

    @Test
    void completeSettingsPass() {
        assertThat(ProductionSettingsCheck.problems(complete())).isEmpty();
    }

    @Test
    void missingSettingsAreAllNamed() {
        List<String> problems = ProductionSettingsCheck.problems(new MockEnvironment());

        assertThat(problems).hasSize(4);
        assertThat(String.join(" ", problems))
                .contains("DB_URL", "DB_USER", "DB_PASSWORD", "APP_BASE_URL");
    }

    @Test
    void blankSettingIsTreatedAsMissing() {
        MockEnvironment environment = complete().withProperty("APP_BASE_URL", "  ");

        assertThat(ProductionSettingsCheck.problems(environment)).singleElement()
                .asString().contains("APP_BASE_URL");
    }

    @Test
    void placeholderPasswordIsRefused() {
        MockEnvironment environment = complete().withProperty("DB_PASSWORD", "agentworks");

        assertThat(ProductionSettingsCheck.problems(environment)).singleElement()
                .asString().contains("placeholder");
    }

    @Test
    void demoProfileIsRefused() {
        MockEnvironment environment = complete();
        environment.setActiveProfiles("prod", "demo");

        assertThat(ProductionSettingsCheck.problems(environment)).singleElement()
                .asString().contains("demo");
    }

    @Test
    void theInsecureProviderAddressSettingIsRefusedInProduction() {
        MockEnvironment environment = complete().withProperty("app.ai.allow-insecure-provider-url", "true");

        assertThat(ProductionSettingsCheck.problems(environment)).singleElement()
                .asString().contains("AI_ALLOW_INSECURE_PROVIDER_URL");
        assertThat(ProductionSettingsCheck.problems(
                complete().withProperty("app.ai.allow-insecure-provider-url", "false"))).isEmpty();
    }
}
