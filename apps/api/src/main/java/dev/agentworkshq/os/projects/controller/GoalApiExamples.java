package dev.agentworkshq.os.projects.controller;

/** Example responses of the goal endpoints shown in the API documentation. */
final class GoalApiExamples {

    private static final String TIME = "\"2026-09-19T10:15:30Z\"";
    private static final String END = ", \"timestamp\": " + TIME + "}";
    private static final String SUCCESS = "{\"status\": \"success\", \"message\": \"";
    private static final String ONE_PAGE =
            ", \"metadata\": {\"currentPage\": 0, \"pageSize\": 10, \"totalPages\": 1, \"totalItems\": 1, \"healthFilterTruncated\": false}";

    private static final String GOAL = "{\"id\": 1, \"productId\": 1, \"productName\": \"Mobile App\", \"title\": \"Ship version 1\", "
            + "\"description\": \"Everything needed for the first public release\", \"status\": \"ACTIVE\", "
            + "\"owner\": {\"id\": 3, \"name\": \"Jane Doe\", \"active\": true}, "
            + "\"startDate\": \"2026-09-01\", \"dueDate\": \"2026-12-01\", "
            + "\"progress\": {\"totalTasks\": 8, \"doneTasks\": 3, \"inProgressTasks\": 2, \"overdueTasks\": 1, "
            + "\"percent\": 37}, \"health\": \"AT_RISK\", "
            + "\"createdOn\": " + TIME + ", \"updatedOn\": " + TIME + "}";

    static final String GOAL_LIST = SUCCESS + "Goals retrieved successfully\", \"data\": [" + GOAL + "]"
            + ONE_PAGE + END;
    static final String GOAL_RETRIEVED = SUCCESS + "Goal retrieved successfully\", \"data\": " + GOAL + END;
    static final String GOAL_CREATED = SUCCESS + "Goal created successfully\", \"data\": " + GOAL + END;
    static final String GOAL_UPDATED = SUCCESS + "Goal updated successfully\", \"data\": " + GOAL + END;

    private static final String ERROR = "{\"status\": \"error\", \"data\": null, \"timestamp\": " + TIME + ", ";

    static final String GOAL_NOT_FOUND = ERROR + "\"errorCode\": \"E042\", \"message\": \"Goal not found\", "
            + "\"path\": \"/api/goals/42\"}";
    static final String INVALID_OWNER = ERROR + "\"errorCode\": \"E043\", "
            + "\"message\": \"The goal owner must be an active member of the organization\", "
            + "\"path\": \"/api/products/1/goals\"}";
    static final String INVALID_SORT = ERROR + "\"errorCode\": \"E046\", "
            + "\"message\": \"Goals can be sorted by createdOn, dueDate or title\", "
            + "\"path\": \"/api/products/1/goals\"}";
    static final String INVALID_DATES = ERROR + "\"errorCode\": \"E047\", "
            + "\"message\": \"The start date must not be after the due date\", "
            + "\"path\": \"/api/products/1/goals\"}";
    static final String INVALID_GOAL = ERROR + "\"errorCode\": \"E005\", \"message\": \"Validation failed\", "
            + "\"errors\": [{\"field\": \"title\", \"message\": \"must not be blank\"}], "
            + "\"path\": \"/api/products/1/goals\"}";

    private GoalApiExamples() {
    }
}
