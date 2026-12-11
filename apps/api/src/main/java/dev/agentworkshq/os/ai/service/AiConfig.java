package dev.agentworkshq.os.ai.service;

import java.time.Clock;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AiProperties.class)
class AiConfig {

    @Bean
    AiProvider aiProvider(AiProperties properties, JsonMapper jsonMapper) {
        // The settings print with a masked key.
        log.info("AI settings: {}", properties);
        log.info(properties.enabled() ? "AI features are on." : "AI features are off: GROQ_API_KEY and GROQ_MODEL are not both set.");
        return new GroqProvider(properties, jsonMapper);
    }

    @Bean
    DailyOrgQuota dailyOrgQuota(AiProperties properties) {
        return new DailyOrgQuota(Clock.systemUTC(), properties.dailyLimitPerOrg());
    }
}
