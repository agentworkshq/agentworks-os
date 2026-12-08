package dev.agentworkshq.os.core.controller;

/** Example responses shown in the API documentation. */
final class MemberApiExamples {

    static final String MEMBER_LIST = """
            {"status": "success", "message": "Members retrieved successfully",
             "data": [{"userId": 1, "name": "Jane Doe", "email": "jane@example.com", "role": "ADMIN",
                       "active": true, "owner": true}],
             "metadata": {"currentPage": 0, "pageSize": 10, "totalPages": 1, "totalItems": 1},
             "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String INVALID_PAGE = """
            {"status": "error", "message": "Page size must be between 1 and 100", "errorCode": "E019",
             "data": null, "errors": [{"field": "size", "message": "Page size must be between 1 and 100"}],
             "path": "/api/members", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String UNAUTHENTICATED = """
            {"status": "error", "message": "Authentication required", "errorCode": "E003",
             "data": null, "path": "/api/members", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String MEMBER = """
            {"status": "success", "message": "Member updated successfully",
             "data": {"userId": 4, "name": "Sam Lee", "email": "sam@example.com", "role": "LEAD", "active": true,
                      "owner": false},
             "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String INVALID_BODY = """
            {"status": "error", "message": "Validation failed", "errorCode": "E005", "data": null,
             "errors": [{"field": "role", "message": "must not be null"}],
             "path": "/api/members/4/role", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String FORBIDDEN = """
            {"status": "error", "message": "Access denied", "errorCode": "E004",
             "data": null, "path": "/api/members/4/role", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String NO_ORGANIZATION = """
            {"status": "error", "message": "You are not an active member of an organization", "errorCode": "E029",
             "data": null, "path": "/api/members", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String NOT_FOUND = """
            {"status": "error", "message": "Organization member not found", "errorCode": "E014",
             "data": null, "path": "/api/members/4/role", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String LAST_ADMIN = """
            {"status": "error", "message": "The organization must keep at least one active administrator",
             "errorCode": "E031", "data": null, "path": "/api/members/4/role",
             "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String OWNER_PROTECTED = """
            {"status": "error", "message": "The organization owner cannot be demoted, deactivated or removed",
             "errorCode": "E032", "data": null, "path": "/api/members/1/status",
             "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String OWN_MEMBERSHIP = """
            {"status": "error", "message": "You cannot deactivate or remove yourself", "errorCode": "E033",
             "data": null, "path": "/api/members/1", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String OTHER_ORGANIZATION = """
            {"status": "error", "message": "This account already belongs to another organization",
             "errorCode": "E030", "data": null, "path": "/api/members/4/status",
             "timestamp": "2026-09-19T10:15:30Z"}""";

    private MemberApiExamples() {
    }
}
