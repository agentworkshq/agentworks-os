package dev.agentworkshq.os.projects.controller;

/** Example responses of the comment endpoints shown in the API documentation. */
final class CommentApiExamples {

    private static final String TIME = "\"2026-09-19T10:15:30Z\"";
    private static final String END = ", \"timestamp\": " + TIME + "}";
    private static final String SUCCESS = "{\"status\": \"success\", \"message\": \"";
    private static final String ONE_PAGE =
            ", \"metadata\": {\"currentPage\": 0, \"pageSize\": 10, \"totalPages\": 1, \"totalItems\": 1}";

    private static final String COMMENT = "{\"id\": 1, \"taskId\": 1, \"body\": \"I can take a look tomorrow.\", "
            + "\"author\": {\"id\": 3, \"name\": \"Jane Doe\", \"active\": true}, "
            + "\"createdOn\": " + TIME + ", \"updatedOn\": " + TIME + ", \"edited\": false}";

    static final String COMMENT_LIST = SUCCESS + "Comments retrieved successfully\", \"data\": [" + COMMENT + "]"
            + ONE_PAGE + END;
    static final String COMMENT_CREATED = SUCCESS + "Comment added successfully\", \"data\": " + COMMENT + END;
    static final String COMMENT_UPDATED = SUCCESS + "Comment updated successfully\", \"data\": " + COMMENT + END;

    private static final String ERROR = "{\"status\": \"error\", \"data\": null, \"timestamp\": " + TIME + ", ";

    static final String COMMENT_NOT_FOUND = ERROR + "\"errorCode\": \"E041\", \"message\": \"Comment not found\", "
            + "\"path\": \"/api/comments/42\"}";
    static final String INVALID_COMMENT = ERROR + "\"errorCode\": \"E005\", \"message\": \"Validation failed\", "
            + "\"errors\": [{\"field\": \"body\", \"message\": \"must not be blank\"}], "
            + "\"path\": \"/api/tasks/1/comments\"}";

    private CommentApiExamples() {
    }
}
