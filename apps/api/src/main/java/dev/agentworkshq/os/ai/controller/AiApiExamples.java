package dev.agentworkshq.os.ai.controller;

/** Example responses of the AI endpoints shown in the API documentation. */
final class AiApiExamples {

    private static final String TIME = "\"2026-09-19T10:15:30Z\"";
    private static final String END = ", \"timestamp\": " + TIME + "}";
    private static final String SUCCESS = "{\"status\": \"success\", \"message\": \"";
    private static final String ERROR = "{\"status\": \"error\", \"data\": null, \"timestamp\": " + TIME + ", ";

    static final String STATUS_ADMIN = SUCCESS + "AI status retrieved successfully\", \"data\": "
            + "{\"enabled\": true, \"model\": \"your-model-name\", \"remainingCallsToday\": 198}" + END;
    static final String STATUS_MEMBER = SUCCESS + "AI status retrieved successfully\", \"data\": "
            + "{\"enabled\": true, \"model\": null, \"remainingCallsToday\": null}" + END;
    static final String PING = SUCCESS + "AI is working\", \"data\": {\"ok\": true, \"latencyMillis\": 412}" + END;

    static final String UNAUTHENTICATED = ERROR + "\"errorCode\": \"E003\", \"message\": \"Authentication required\", "
            + "\"path\": \"/api/ai/status\"}";
    static final String FORBIDDEN = ERROR + "\"errorCode\": \"E004\", \"message\": \"Access denied\", "
            + "\"path\": \"/api/ai/ping\"}";
    static final String NOT_CONFIGURED = ERROR + "\"errorCode\": \"E048\", \"message\": \"AI is not configured\", "
            + "\"path\": \"/api/ai/ping\"}";
    static final String SETUP_PROBLEM = ERROR + "\"errorCode\": \"E049\", \"message\": "
            + "\"AI is not available because of a setup problem. Ask an administrator to check the AI settings\", "
            + "\"path\": \"/api/ai/ping\"}";
    static final String PROVIDER_BUSY = ERROR + "\"errorCode\": \"E050\", "
            + "\"message\": \"The AI provider is busy. Try again in 20 seconds\", \"path\": \"/api/ai/ping\"}";
    static final String PROVIDER_UNAVAILABLE = ERROR + "\"errorCode\": \"E051\", "
            + "\"message\": \"The AI provider did not answer in time. Try again later\", \"path\": \"/api/ai/ping\"}";
    static final String UNUSABLE_ANSWER = ERROR + "\"errorCode\": \"E052\", "
            + "\"message\": \"The AI provider sent an answer that cannot be used\", \"path\": \"/api/ai/ping\"}";
    static final String USER_LIMIT = ERROR + "\"errorCode\": \"E054\", "
            + "\"message\": \"Too many AI requests. Try again later\", \"path\": \"/api/ai/ping\"}";
    static final String ORG_LIMIT = ERROR + "\"errorCode\": \"E055\", "
            + "\"message\": \"The daily AI limit of your organization is used up. Try again tomorrow (UTC)\", "
            + "\"path\": \"/api/ai/ping\"}";

    private AiApiExamples() {
    }
}
