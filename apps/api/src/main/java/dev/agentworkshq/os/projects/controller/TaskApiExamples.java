package dev.agentworkshq.os.projects.controller;

/** Example responses of the task endpoints shown in the API documentation. */
final class TaskApiExamples {

    private static final String TIME = "\"2026-09-19T10:15:30Z\"";
    private static final String END = ", \"timestamp\": " + TIME + "}";
    private static final String SUCCESS = "{\"status\": \"success\", \"message\": \"";
    private static final String ONE_PAGE =
            ", \"metadata\": {\"currentPage\": 0, \"pageSize\": 10, \"totalPages\": 1, \"totalItems\": 1}";

    private static final String TASK = "{\"id\": 1, \"title\": \"Fix the login screen\", "
            + "\"description\": null, \"status\": \"TODO\", \"priority\": \"HIGH\", "
            + "\"assignee\": {\"id\": 3, \"name\": \"Jane Doe\", \"active\": true}, "
            + "\"reporter\": {\"id\": 2, \"name\": \"John Smith\"}, \"productId\": 1, "
            + "\"productName\": \"Mobile App\", \"team\": {\"id\": 1, \"name\": \"Mobile Core\"}, "
            + "\"goal\": {\"id\": 1, \"title\": \"Ship version 1\"}, "
            + "\"dueDate\": \"2026-10-01\", \"overdue\": false, \"position\": 0, "
            + "\"createdOn\": " + TIME + ", \"updatedOn\": " + TIME + "}";

    static final String TASK_LIST = SUCCESS + "Tasks retrieved successfully\", \"data\": [" + TASK + "]"
            + ONE_PAGE + END;
    static final String TASK_RETRIEVED = SUCCESS + "Task retrieved successfully\", \"data\": " + TASK + END;
    static final String TASK_CREATED = SUCCESS + "Task created successfully\", \"data\": " + TASK + END;
    static final String TASK_UPDATED = SUCCESS + "Task updated successfully\", \"data\": " + TASK + END;
    static final String TASK_MOVED = SUCCESS + "Task moved successfully\", \"data\": " + TASK + END;
    static final String BOARD = SUCCESS + "Board retrieved successfully\", \"data\": {\"columns\": "
            + "{\"TODO\": [" + TASK + "], \"IN_PROGRESS\": [], \"IN_REVIEW\": [], \"DONE\": []}}, "
            + "\"metadata\": {\"itemCount\": 1, \"limit\": 500, \"truncated\": false}" + END;

    private static final String ERROR = "{\"status\": \"error\", \"data\": null, \"timestamp\": " + TIME + ", ";

    static final String TASK_NOT_FOUND = ERROR + "\"errorCode\": \"E036\", \"message\": \"Task not found\", "
            + "\"path\": \"/api/tasks/42\"}";
    static final String INVALID_ASSIGNEE = ERROR + "\"errorCode\": \"E037\", "
            + "\"message\": \"The assignee must be an active member of the organization\", "
            + "\"path\": \"/api/products/1/tasks\"}";
    static final String TEAM_OF_OTHER_PRODUCT = ERROR + "\"errorCode\": \"E038\", "
            + "\"message\": \"The team does not belong to the product of the task\", "
            + "\"path\": \"/api/products/1/tasks\"}";
    static final String GOAL_OF_OTHER_PRODUCT = ERROR + "\"errorCode\": \"E044\", "
            + "\"message\": \"The goal does not belong to the product of the task\", "
            + "\"path\": \"/api/products/1/tasks\"}";
    static final String GOAL_ARCHIVED = ERROR + "\"errorCode\": \"E045\", "
            + "\"message\": \"An archived goal cannot get new tasks\", "
            + "\"path\": \"/api/tasks/1\"}";
    static final String INVALID_SORT =ERROR + "\"errorCode\": \"E039\", "
            + "\"message\": \"Tasks can be sorted by createdOn, dueDate or priority\", "
            + "\"path\": \"/api/products/1/tasks\"}";
    static final String INVALID_TASK = ERROR + "\"errorCode\": \"E005\", \"message\": \"Validation failed\", "
            + "\"errors\": [{\"field\": \"title\", \"message\": \"must not be blank\"}], "
            + "\"path\": \"/api/products/1/tasks\"}";

    private TaskApiExamples() {
    }
}
