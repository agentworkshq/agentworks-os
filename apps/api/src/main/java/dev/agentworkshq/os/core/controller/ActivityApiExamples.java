package dev.agentworkshq.os.core.controller;

/** Example responses shown in the API documentation. */
final class ActivityApiExamples {

    static final String LIST = """
            {"status": "success", "message": "Activity retrieved successfully",
             "data": [{"id": 12, "createdOn": "2026-09-19T10:15:30Z", "action": "MEMBER_ROLE_CHANGED",
                       "detail": "user 4, MEMBER to LEAD", "userName": "Jane Doe"}],
             "metadata": {"currentPage": 0, "pageSize": 10, "totalPages": 1, "totalItems": 1},
             "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String INVALID_PAGE = """
            {"status": "error", "message": "Page size must be between 1 and 100", "errorCode": "E019",
             "data": null, "errors": [{"field": "size", "message": "Page size must be between 1 and 100"}],
             "path": "/api/activity", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String UNAUTHENTICATED = """
            {"status": "error", "message": "Authentication required", "errorCode": "E003",
             "data": null, "path": "/api/activity", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String FORBIDDEN = """
            {"status": "error", "message": "Access denied", "errorCode": "E004",
             "data": null, "path": "/api/activity", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String NO_ORGANIZATION = """
            {"status": "error", "message": "You are not an active member of an organization", "errorCode": "E029",
             "data": null, "path": "/api/activity", "timestamp": "2026-09-19T10:15:30Z"}""";

    private ActivityApiExamples() {
    }
}
