package dev.agentworkshq.os.ai.service;

import dev.agentworkshq.os.ai.dto.AiRequest;
import dev.agentworkshq.os.ai.dto.AiResponse;

/**
 * A service that runs chat completions. Part of the public interface of the ai module, for tests and for
 * other providers; features call {@link AiGateway} instead, which adds the checks.
 */
public interface AiProvider {

    /**
     * Runs one chat completion. Failures are thrown as application exceptions with their own error codes
     * and never carry text of the provider.
     */
    AiResponse complete(AiRequest request);
}
