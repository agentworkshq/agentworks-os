package dev.agentworkshq.os.ai.service;

import dev.agentworkshq.os.ai.dto.AiRequest;
import dev.agentworkshq.os.ai.dto.AiResponse;

/**
 * A service that runs chat completions. Private to the ai module: every other part of the application
 * calls {@link AiGateway}, which adds the limits, the audit entry and the protection of the input.
 */
interface AiProvider {

    /**
     * Runs one chat completion. Failures are thrown as application exceptions with their own error codes
     * and never carry text of the provider.
     */
    AiResponse complete(AiRequest request);
}
