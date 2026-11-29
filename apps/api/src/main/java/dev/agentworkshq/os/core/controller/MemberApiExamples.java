package dev.agentworkshq.os.core.controller;

/** Example responses shown in the API documentation. */
final class MemberApiExamples {

    static final String MEMBER_LIST = """
            {"status": "success", "message": "Members retrieved successfully",
             "data": [{"id": 1, "name": "Jane Doe", "email": "jane@example.com", "role": "ADMIN"}],
             "metadata": {"currentPage": 0, "pageSize": 10, "totalPages": 1, "totalItems": 1},
             "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String INVALID_PAGE = """
            {"status": "error", "message": "Page size must be between 1 and 100", "errorCode": "E019",
             "data": null, "errors": [{"field": "size", "message": "Page size must be between 1 and 100"}],
             "path": "/api/members", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String UNAUTHENTICATED = """
            {"status": "error", "message": "Authentication required", "errorCode": "E003",
             "data": null, "path": "/api/members", "timestamp": "2026-09-19T10:15:30Z"}""";

    private MemberApiExamples() {
    }
}
