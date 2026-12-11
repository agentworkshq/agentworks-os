package dev.agentworkshq.os.ai.service;

import dev.agentworkshq.os.ai.dto.AiGatewayRequest;
import dev.agentworkshq.os.ai.dto.AiGatewayResponse;

/**
 * What other modules call to use AI. Part of the public interface of the ai module.
 *
 * <p>The gateway checks that AI is configured, applies the limit of the caller and of the organization,
 * cuts overlong input, wraps user text as data, checks the answer and writes the activity entry. It works
 * for the logged-in caller of the current request.
 *
 * <p>The answer is a suggestion. Callers show it to a person who confirms it, and never run it or treat it
 * as an action.
 */
public interface AiGateway {

    AiGatewayResponse complete(AiGatewayRequest request);

    /** The most characters of data one call carries; callers that choose what to cut can plan with it. */
    int maxInputChars();
}
