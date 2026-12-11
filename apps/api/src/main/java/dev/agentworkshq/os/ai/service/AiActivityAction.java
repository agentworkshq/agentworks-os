package dev.agentworkshq.os.ai.service;

import dev.agentworkshq.os.core.service.ActivityAction;

/** Actions of the ai module. */
enum AiActivityAction implements ActivityAction {
    /** Text left the server for the AI provider. The detail is only the name of the feature. */
    AI_USED
}
