package dev.agentworkshq.os.projects.controller;

/** Example responses of the AI endpoints of goals and tasks shown in the API documentation. */
final class ProjectAiApiExamples {

    private static final String TIME = "\"2026-09-19T10:15:30Z\"";
    private static final String END = ", \"timestamp\": " + TIME + "}";
    private static final String SUCCESS = "{\"status\": \"success\", \"message\": \"";
    private static final String ERROR = "{\"status\": \"error\", \"data\": null, \"timestamp\": " + TIME + ", ";

    static final String REQUEST = "{\"focus\": \"onboarding\", \"count\": 3}";

    static final String SUGGESTIONS = SUCCESS + "Task suggestions created successfully\", \"data\": ["
            + "{\"title\": \"Write the welcome email\", \"description\": \"Explain the first three steps.\", "
            + "\"priority\": \"MEDIUM\"}, "
            + "{\"title\": \"Add a setup checklist\", \"description\": \"\", \"priority\": \"HIGH\"}], "
            + "\"metadata\": {\"inputTruncated\": false, \"droppedDuplicates\": true}" + END;

    static final String SUMMARY = SUCCESS + "Task summary created successfully\", \"data\": "
            + "{\"summary\": \"The login page is built; the error messages still need review.\", "
            + "\"openQuestions\": [\"Who approves the wording of the messages?\"], "
            + "\"nextSteps\": [\"Review the error messages\", \"Test the page on a phone\"]}, "
            + "\"metadata\": {\"inputTruncated\": false}" + END;

    static final String NOTHING_TO_SUMMARIZE = ERROR + "\"errorCode\": \"E056\", "
            + "\"message\": \"There is nothing to summarize yet. Add a description or a comment first\", "
            + "\"path\": \"/api/tasks/7/ai/summary\"}";
    static final String INVALID_REQUEST = ERROR + "\"errorCode\": \"E005\", \"message\": \"Validation failed\", "
            + "\"errors\": [{\"field\": \"count\", \"message\": \"must be less than or equal to 8\"}], "
            + "\"path\": \"/api/goals/3/ai/task-suggestions\"}";
    static final String GOAL_NOT_FOUND = ERROR + "\"errorCode\": \"E042\", \"message\": \"Goal not found\", "
            + "\"path\": \"/api/goals/42/ai/task-suggestions\"}";
    static final String TASK_NOT_FOUND = ERROR + "\"errorCode\": \"E036\", \"message\": \"Task not found\", "
            + "\"path\": \"/api/tasks/42/ai/summary\"}";
    static final String NOT_CONFIGURED = ERROR + "\"errorCode\": \"E048\", \"message\": \"AI is not configured\", "
            + "\"path\": \"/api/tasks/7/ai/summary\"}";
    static final String USER_LIMIT = ERROR + "\"errorCode\": \"E054\", "
            + "\"message\": \"Too many AI requests. Try again later\", \"path\": \"/api/tasks/7/ai/summary\"}";
    static final String ORG_LIMIT = ERROR + "\"errorCode\": \"E055\", "
            + "\"message\": \"The daily AI limit of your organization is used up. Try again tomorrow (UTC)\", "
            + "\"path\": \"/api/tasks/7/ai/summary\"}";
    static final String UNUSABLE_ANSWER = ERROR + "\"errorCode\": \"E052\", "
            + "\"message\": \"The AI provider sent an answer that cannot be used\", "
            + "\"path\": \"/api/tasks/7/ai/summary\"}";
    static final String PROVIDER_UNAVAILABLE = ERROR + "\"errorCode\": \"E051\", "
            + "\"message\": \"The AI provider did not answer in time. Try again later\", "
            + "\"path\": \"/api/tasks/7/ai/summary\"}";

    private ProjectAiApiExamples() {
    }
}
