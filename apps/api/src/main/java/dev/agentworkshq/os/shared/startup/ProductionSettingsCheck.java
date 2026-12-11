package dev.agentworkshq.os.shared.startup;

import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Stops a production start that is missing required settings or still uses the placeholder database
 * password. It runs before any other bean is created, so nothing connects to the database first.
 * Local development, without the {@code prod} profile, keeps its defaults.
 */
@Component
@Profile("prod")
class ProductionSettingsCheck implements BeanFactoryPostProcessor, EnvironmentAware {

    static final String PLACEHOLDER_PASSWORD = "agentworks";
    private static final List<String> REQUIRED = List.of("DB_URL", "DB_USER", "DB_PASSWORD", "APP_BASE_URL");

    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        List<String> problems = problems(environment);
        if (!problems.isEmpty()) {
            throw new InvalidSettingsException(problems);
        }
    }

    static List<String> problems(Environment environment) {
        List<String> problems = new ArrayList<>();
        if (Boolean.parseBoolean(environment.getProperty("app.ai.allow-insecure-provider-url", "false"))) {
            problems.add("AI_ALLOW_INSECURE_PROVIDER_URL must not be true in production.");
        }
        for (String name : REQUIRED) {
            String value = environment.getProperty(name);
            if (value == null || value.isBlank()) {
                problems.add(name + " is not set. It is required in production.");
            }
        }
        String password = environment.getProperty("DB_PASSWORD");
        if (password != null && PLACEHOLDER_PASSWORD.equalsIgnoreCase(password.trim())) {
            problems.add("DB_PASSWORD is the placeholder \"" + PLACEHOLDER_PASSWORD
                    + "\". Choose a strong password; the placeholder is only for local development.");
        }
        if (environment.matchesProfiles("demo")) {
            problems.add("The demo profile must not be active in production. Remove it from SPRING_PROFILES_ACTIVE.");
        }
        return problems;
    }
}
