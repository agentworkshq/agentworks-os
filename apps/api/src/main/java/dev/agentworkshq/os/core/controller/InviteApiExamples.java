package dev.agentworkshq.os.core.controller;

/** Example responses shown in the API documentation. */
final class InviteApiExamples {

    private static final String INVITE_DATA = """
            {"id": 1, "email": "sam@example.com", "role": "MEMBER", "teamId": 3, "status": "PENDING",
             "invitedBy": 1, "expiresAt": "2026-09-26T10:15:30Z", "acceptedAt": null,
             "createdOn": "2026-09-19T10:15:30Z"}""";

    private static final String END = ", \"timestamp\": \"2026-09-19T10:15:30Z\"}";

    static final String CREATED = "{\"status\": \"success\", \"message\": \"Invite created successfully\", "
            + "\"data\": " + INVITE_DATA + ", \"metadata\": {\"emailSent\": true}" + END;

    static final String RESENT = "{\"status\": \"success\", \"message\": \"Invite sent again successfully\", "
            + "\"data\": " + INVITE_DATA + ", \"metadata\": {\"emailSent\": true}" + END;

    static final String LIST = "{\"status\": \"success\", \"message\": \"Invites retrieved successfully\", "
            + "\"data\": [" + INVITE_DATA + "], "
            + "\"metadata\": {\"currentPage\": 0, \"pageSize\": 10, \"totalPages\": 1, \"totalItems\": 1}" + END;

    static final String INFO = """
            {"status": "success", "message": "Invite retrieved successfully",
             "data": {"email": "sam@example.com", "orgName": "Acme", "role": "MEMBER", "userExists": false},
             "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String ACCEPTED = """
            {"status": "success", "message": "Invite accepted successfully",
             "data": {"user": {"id": 2, "name": "Sam Lee", "email": "sam@example.com"},
                      "organization": {"id": 1, "name": "Acme", "slug": "acme"}, "role": "MEMBER"},
             "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String CREATE_INVALID = """
            {"status": "error", "message": "Validation failed", "errorCode": "E005", "data": null,
             "errors": [{"field": "email", "message": "must be a well-formed email address"}],
             "path": "/api/invites", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String INVALID_PAGE = """
            {"status": "error", "message": "Page size must be between 1 and 100", "errorCode": "E019",
             "data": null, "errors": [{"field": "size", "message": "Page size must be between 1 and 100"}],
             "path": "/api/invites", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String UNAUTHENTICATED = """
            {"status": "error", "message": "Authentication required", "errorCode": "E003",
             "data": null, "path": "/api/invites", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String FORBIDDEN = """
            {"status": "error", "message": "Access denied", "errorCode": "E004",
             "data": null, "path": "/api/invites", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String TEAM_NOT_FOUND = """
            {"status": "error", "message": "Team not found", "errorCode": "E013",
             "data": null, "path": "/api/invites", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String ALREADY_MEMBER = """
            {"status": "error", "message": "This person is already a member of the organization",
             "errorCode": "E020", "data": null, "path": "/api/invites",
             "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String ALREADY_INVITED = """
            {"status": "error", "message": "There is already a pending invite for this email",
             "errorCode": "E021", "data": null, "path": "/api/invites",
             "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String CREATE_LIMITED = """
            {"status": "error", "message": "Too many requests. Try again later", "errorCode": "E028",
             "data": null, "path": "/api/invites", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String NOT_FOUND = """
            {"status": "error", "message": "Invite not found", "errorCode": "E023",
             "data": null, "path": "/api/invites/9", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String CANNOT_RESEND = """
            {"status": "error", "message": "Only pending or expired invites can be sent again",
             "errorCode": "E024", "data": null, "path": "/api/invites/1/resend",
             "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String CANNOT_REVOKE = """
            {"status": "error", "message": "Only pending invites can be revoked", "errorCode": "E025",
             "data": null, "path": "/api/invites/1", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String TOKEN_MISSING = """
            {"status": "error", "message": "Validation failed", "errorCode": "E005", "data": null,
             "errors": [{"field": "token", "message": "is required"}],
             "path": "/api/invites/info", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String INFO_UNUSABLE = """
            {"status": "error", "message": "Invite is invalid or no longer available", "errorCode": "E022",
             "data": null, "path": "/api/invites/info", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String ACCEPT_UNUSABLE = """
            {"status": "error", "message": "Invite is invalid or no longer available", "errorCode": "E022",
             "data": null, "path": "/api/invites/accept", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String ACCOUNT_DETAILS_MISSING = """
            {"status": "error", "message": "Name and password are required to create an account",
             "errorCode": "E027", "data": null, "path": "/api/invites/accept",
             "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String WRONG_ACCOUNT = """
            {"status": "error", "message": "Log in with the invited email address to accept this invite",
             "errorCode": "E026", "data": null, "path": "/api/invites/accept",
             "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String ACCEPT_ALREADY_MEMBER = """
            {"status": "error", "message": "This person is already a member of the organization",
             "errorCode": "E020", "data": null, "path": "/api/invites/accept",
             "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String ACCEPT_LIMITED = """
            {"status": "error", "message": "Too many requests. Try again later", "errorCode": "E028",
             "data": null, "path": "/api/invites/accept", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String RESEND_LIMITED = """
            {"status": "error", "message": "Too many requests. Try again later", "errorCode": "E028",
             "data": null, "path": "/api/invites/1/resend", "timestamp": "2026-09-19T10:15:30Z"}""";

    private InviteApiExamples() {
    }
}
