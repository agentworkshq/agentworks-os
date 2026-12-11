package dev.agentworkshq.os.ai.service;

import dev.agentworkshq.os.ai.dto.AiRequest;
import dev.agentworkshq.os.ai.dto.AiResponse;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.AppException;
import dev.agentworkshq.os.shared.exception.BaseException;
import dev.agentworkshq.os.shared.exception.RetryAfterException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs chat completions on Groq through its OpenAI-compatible API. Nothing the provider sends back is passed
 * on in errors or logs, and the key appears only in the request header. Calls are not repeated.
 */
@Slf4j
final class GroqProvider implements AiProvider {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final long DEFAULT_RETRY_SECONDS = 30;
    private static final long MAX_RETRY_SECONDS = 3600;

    private final AiProperties properties;
    private final JsonMapper jsonMapper;
    private final RestClient client;

    GroqProvider(AiProperties properties, JsonMapper jsonMapper) {
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        // Redirects are not followed, so the key is never sent to another address.
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .version(HttpClient.Version.HTTP_1_1)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(properties.timeoutSeconds()));
        this.client = RestClient.builder().baseUrl(properties.groq().baseUrl()).requestFactory(factory).build();
    }

    @Override
    public AiResponse complete(AiRequest request) {
        String answer;
        try {
            answer = client.post()
                    .uri("/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.groq().apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(body(request))
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException e) {
            throw refused(e);
        } catch (ResourceAccessException e) {
            // The JDK client fails a 401 that has no WWW-Authenticate header instead of returning it.
            if (e.getCause() != null && String.valueOf(e.getCause().getMessage()).contains("WWW-Authenticate")) {
                log.error("The AI provider refused the credentials (HTTP 401). Check GROQ_API_KEY and GROQ_MODEL.");
                throw new AppException(ErrorMessages.E049);
            }
            // Only the kind of failure is logged: the message of the exception may quote the address.
            log.warn("The AI provider could not be reached: {}", e.getCause() == null ? "unknown cause"
                    : e.getCause().getClass().getSimpleName());
            throw new AppException(ErrorMessages.E051);
        } catch (RestClientException e) {
            log.warn("The answer of the AI provider could not be read");
            throw new AppException(ErrorMessages.E052);
        }
        return read(answer);
    }

    private String body(AiRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.groq().model());
        body.put("messages", List.of(
                Map.of("role", "system", "content", request.systemText()),
                Map.of("role", "user", "content", request.userText())));
        body.put("max_completion_tokens", request.maxOutputTokens());
        if (request.jsonOnly()) {
            body.put("response_format", Map.of("type", "json_object"));
        }
        return jsonMapper.writeValueAsString(body);
    }

    /** Maps the status of a refusal. Only the status is logged, never the body. */
    private BaseException refused(RestClientResponseException e) {
        int status = e.getStatusCode().value();
        if (status == 401 || status == 403) {
            log.error("The AI provider refused the credentials (HTTP {}). Check GROQ_API_KEY and GROQ_MODEL.", status);
            return new AppException(ErrorMessages.E049);
        }
        if (status == 404) {
            log.error("The AI provider does not know the address or the model (HTTP 404). "
                    + "Check GROQ_MODEL and GROQ_BASE_URL.");
            return new AppException(ErrorMessages.E049);
        }
        if (status == 429) {
            long seconds = retryAfter(e.getResponseHeaders());
            log.warn("The AI provider limits the calls (HTTP 429), retry after {} seconds", seconds);
            return new RetryAfterException(ErrorMessages.E050, seconds, seconds);
        }
        if (status >= 500) {
            log.warn("The AI provider failed (HTTP {})", status);
            return new AppException(ErrorMessages.E051);
        }
        log.warn("The AI provider refused the request (HTTP {})", status);
        return new AppException(ErrorMessages.E052);
    }

    private static long retryAfter(HttpHeaders headers) {
        String value = headers == null ? null : headers.getFirst(HttpHeaders.RETRY_AFTER);
        try {
            long seconds = value == null ? DEFAULT_RETRY_SECONDS : Long.parseLong(value.strip());
            return Math.min(Math.max(seconds, 1), MAX_RETRY_SECONDS);
        } catch (NumberFormatException e) {
            return DEFAULT_RETRY_SECONDS;
        }
    }

    private AiResponse read(String answer) {
        JsonNode root;
        try {
            root = answer == null || answer.isBlank() ? null : jsonMapper.readTree(answer);
        } catch (JacksonException e) {
            root = null;
        }
        JsonNode content = root == null ? null : root.path("choices").path(0).path("message").path("content");
        if (content == null || !content.isString() || content.asString().isBlank()) {
            log.warn("The AI provider sent an answer without usable text");
            throw new AppException(ErrorMessages.E052);
        }
        JsonNode usage = root.path("usage");
        return new AiResponse(content.asString(), tokens(usage.path("prompt_tokens")),
                tokens(usage.path("completion_tokens")));
    }

    private static Integer tokens(JsonNode node) {
        return node.isInt() && node.intValue() >= 0 ? node.intValue() : null;
    }
}
