package dev.agentworkshq.os.projects.controller;

/** Example responses shown in the API documentation. */
final class ProjectApiExamples {

    private static final String TIME = "\"2026-09-19T10:15:30Z\"";
    private static final String END = ", \"timestamp\": " + TIME + "}";
    private static final String SUCCESS = "{\"status\": \"success\", \"message\": \"";
    private static final String ONE_PAGE =
            ", \"metadata\": {\"currentPage\": 0, \"pageSize\": 10, \"totalPages\": 1, \"totalItems\": 1}";

    private static final String PRODUCT = "{\"id\": 1, \"name\": \"Mobile App\", \"description\": \"iOS and Android\", "
            + "\"createdOn\": " + TIME + ", \"updatedOn\": " + TIME + "}";
    private static final String TEAM = "{\"id\": 1, \"productId\": 1, \"name\": \"Mobile Core\", "
            + "\"description\": null, \"leadUserId\": 2, \"createdOn\": " + TIME + ", \"updatedOn\": " + TIME + "}";
    private static final String MEMBER = "{\"id\": 1, \"teamId\": 1, \"userId\": 3, \"userName\": \"Jane Doe\", "
            + "\"userEmail\": \"jane@example.com\", \"role\": \"MEMBER\", "
            + "\"createdOn\": " + TIME + "}";

    static final String PRODUCT_LIST =
            SUCCESS + "Products retrieved successfully\", \"data\": [" + PRODUCT + "]" + ONE_PAGE + END;
    static final String PRODUCT_RETRIEVED = SUCCESS + "Product retrieved successfully\", \"data\": " + PRODUCT + END;
    static final String PRODUCT_CREATED = SUCCESS + "Product created successfully\", \"data\": " + PRODUCT + END;
    static final String PRODUCT_UPDATED = SUCCESS + "Product updated successfully\", \"data\": " + PRODUCT + END;

    static final String TEAM_LIST =
            SUCCESS + "Teams retrieved successfully\", \"data\": [" + TEAM + "]" + ONE_PAGE + END;
    static final String TEAM_RETRIEVED = SUCCESS + "Team retrieved successfully\", \"data\": " + TEAM + END;
    static final String TEAM_CREATED = SUCCESS + "Team created successfully\", \"data\": " + TEAM + END;
    static final String TEAM_UPDATED = SUCCESS + "Team updated successfully\", \"data\": " + TEAM + END;

    static final String MEMBER_LIST =
            SUCCESS + "Team members retrieved successfully\", \"data\": [" + MEMBER + "]" + ONE_PAGE + END;
    static final String MEMBER_ADDED = SUCCESS + "Team member added successfully\", \"data\": " + MEMBER + END;
    static final String MEMBER_MOVED = SUCCESS + "Team member moved successfully\", \"data\": " + MEMBER + END;
    static final String SUMMARY = SUCCESS + "Summary retrieved successfully\", \"data\": "
            + "{\"products\": 3, \"teams\": 5, \"activeMembers\": 12, \"pendingInvites\": 2, "
            + "\"openTasks\": 27, \"overdueTasks\": 4, \"myOpenTasks\": 6, \"activeGoals\": 4, \"atRiskGoals\": 1}, "
            + "\"metadata\": {\"goalCountsTruncated\": false}" + END;

    private static final String ERROR = "{\"status\": \"error\", \"data\": null, \"timestamp\": " + TIME + ", ";

    static final String INVALID_BODY = ERROR + "\"errorCode\": \"E005\", \"message\": \"Validation failed\", "
            + "\"errors\": [{\"field\": \"name\", \"message\": \"must not be blank\"}], "
            + "\"path\": \"/api/products\"}";
    static final String INVALID_USER_ID = ERROR + "\"errorCode\": \"E005\", \"message\": \"Validation failed\", "
            + "\"errors\": [{\"field\": \"userId\", \"message\": \"is required\"}], "
            + "\"path\": \"/api/teams/1/members\"}";
    static final String INVALID_PAGE = ERROR + "\"errorCode\": \"E019\", "
            + "\"message\": \"Page size must be between 1 and 100\", "
            + "\"errors\": [{\"field\": \"size\", \"message\": \"Page size must be between 1 and 100\"}], "
            + "\"path\": \"/api/products\"}";
    static final String UNAUTHENTICATED = ERROR + "\"errorCode\": \"E003\", "
            + "\"message\": \"Authentication required\", \"path\": \"/api/products\"}";
    static final String FORBIDDEN = ERROR + "\"errorCode\": \"E004\", \"message\": \"Access denied\", "
            + "\"path\": \"/api/products\"}";
    static final String PRODUCT_NOT_FOUND = ERROR + "\"errorCode\": \"E012\", "
            + "\"message\": \"Product not found\", \"path\": \"/api/products/42\"}";
    static final String TEAM_NOT_FOUND = ERROR + "\"errorCode\": \"E013\", \"message\": \"Team not found\", "
            + "\"path\": \"/api/teams/42\"}";
    static final String LEAD_OR_PRODUCT_NOT_FOUND = ERROR + "\"errorCode\": \"E014\", "
            + "\"message\": \"Organization member not found\", \"path\": \"/api/products/1/teams\"}";
    static final String MEMBER_NOT_FOUND = ERROR + "\"errorCode\": \"E015\", "
            + "\"message\": \"Team member not found\", \"path\": \"/api/teams/1/members\"}";
    static final String PRODUCT_HAS_TEAMS = ERROR + "\"errorCode\": \"E016\", "
            + "\"message\": \"Product still has teams. Delete its teams first\", \"path\": \"/api/products/1\"}";
    static final String ALREADY_MEMBER = ERROR + "\"errorCode\": \"E017\", "
            + "\"message\": \"User is already a member of this team\", \"path\": \"/api/teams/1/members\"}";

    static final String NO_ORGANIZATION = ERROR + "\"errorCode\": \"E029\", "
            + "\"message\": \"You are not an active member of an organization\", "
            + "\"path\": \"/api/dashboard/summary\"}";
    static final String MOVE_NOT_FOUND = ERROR + "\"errorCode\": \"E014\", "
            + "\"message\": \"Organization member not found\", \"path\": \"/api/members/3/team\"}";

    private ProjectApiExamples() {
    }
}
