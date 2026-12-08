package dev.agentworkshq.os.core.controller;

/** Example responses shown in the API documentation. */
final class AuthApiExamples {

    private static final String PROFILE_DATA = """
            {"user": {"id": 1, "name": "Jane Doe", "email": "jane@example.com"},
             "organization": {"id": 1, "name": "Acme", "slug": "acme"}, "role": "ADMIN"}""";

    private static final String SUCCESS_START = "{\"status\": \"success\", \"message\": \"";
    private static final String SUCCESS_END =
            "\", \"data\": " + PROFILE_DATA + ", \"timestamp\": \"2026-09-19T10:15:30Z\"}";

    static final String SIGNUP_CREATED = SUCCESS_START + "Account created successfully" + SUCCESS_END;
    static final String LOGGED_IN = SUCCESS_START + "Logged in successfully" + SUCCESS_END;
    static final String PROFILE = SUCCESS_START + "User retrieved successfully" + SUCCESS_END;

    static final String VALIDATION_FAILED = """
            {"status": "error", "message": "Validation failed", "errorCode": "E005", "data": null,
             "errors": [{"field": "password", "message": "must be at least 8 characters"}],
             "path": "/api/auth/signup", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String LOGIN_INVALID = """
            {"status": "error", "message": "Validation failed", "errorCode": "E005", "data": null,
             "errors": [{"field": "email", "message": "must not be blank"}],
             "path": "/api/auth/login", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String EMAIL_TAKEN = """
            {"status": "error", "message": "An account with this email already exists", "errorCode": "E011",
             "data": null, "path": "/api/auth/signup", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String WRONG_CREDENTIALS = """
            {"status": "error", "message": "Invalid email or password", "errorCode": "E010",
             "data": null, "path": "/api/auth/login", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String SIGNUP_FORBIDDEN = """
            {"status": "error", "message": "Access denied", "errorCode": "E004",
             "data": null, "path": "/api/auth/signup", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String LOGIN_FORBIDDEN = """
            {"status": "error", "message": "Access denied", "errorCode": "E004",
             "data": null, "path": "/api/auth/login", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String LOGOUT_FORBIDDEN = """
            {"status": "error", "message": "Access denied", "errorCode": "E004",
             "data": null, "path": "/api/auth/logout", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String LOGOUT_UNAUTHENTICATED = """
            {"status": "error", "message": "Authentication required", "errorCode": "E003",
             "data": null, "path": "/api/auth/logout", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String PROFILE_UNAUTHENTICATED = """
            {"status": "error", "message": "Authentication required", "errorCode": "E003",
             "data": null, "path": "/api/auth/me", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String SIGNUP_LIMITED = """
            {"status": "error", "message": "Too many requests. Try again later", "errorCode": "E028",
             "data": null, "path": "/api/auth/signup", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String LOGIN_LIMITED = """
            {"status": "error", "message": "Too many requests. Try again later", "errorCode": "E028",
             "data": null, "path": "/api/auth/login", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String FORGOT_ACCEPTED = """
            {"status": "success", "message": "If an account has this address, a reset link is on its way",
             "data": null, "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String FORGOT_INVALID = """
            {"status": "error", "message": "Validation failed", "errorCode": "E005",
             "data": null, "errors": [{"field": "email", "message": "must be a well-formed email address"}], "path": "/api/auth/forgot-password", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String FORGOT_FORBIDDEN = """
            {"status": "error", "message": "You do not have permission to perform this action", "errorCode": "E004",
             "data": null, "path": "/api/auth/forgot-password", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String FORGOT_LIMITED = """
            {"status": "error", "message": "Too many requests. Try again later", "errorCode": "E028",
             "data": null, "path": "/api/auth/forgot-password", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String RESET_INVALID = """
            {"status": "error", "message": "Validation failed", "errorCode": "E005",
             "data": null, "errors": [{"field": "password", "message": "must be at least 8 characters"}], "path": "/api/auth/reset-password", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String RESET_FORBIDDEN = """
            {"status": "error", "message": "You do not have permission to perform this action", "errorCode": "E004",
             "data": null, "path": "/api/auth/reset-password", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String RESET_UNKNOWN = """
            {"status": "error", "message": "Password reset link is invalid or no longer available", "errorCode": "E034",
             "data": null, "path": "/api/auth/reset-password", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String RESET_LIMITED = """
            {"status": "error", "message": "Too many requests. Try again later", "errorCode": "E028",
             "data": null, "path": "/api/auth/reset-password", "timestamp": "2026-09-19T10:15:30Z"}""";

    static final String SIGNUP_DISABLED = """
            {"status": "error", "message": "Signup is disabled", "errorCode": "E035",
             "data": null, "path": "/api/auth/signup", "timestamp": "2026-09-19T10:15:30Z"}""";

    private AuthApiExamples() {
    }
}
