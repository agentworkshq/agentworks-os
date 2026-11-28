package dev.agentworkshq.os.shared.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.json.JSONException;
import org.junit.jupiter.api.Test;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import tools.jackson.databind.json.JsonMapper;

/**
 * Success and error responses share one shape: status, message, data and timestamp are always
 * written, with data as null on errors. The error code, pagination metadata, field errors and
 * request path appear only when set.
 */
@JsonTest
class ApiResponseJsonTest {

    private static final Instant TIMESTAMP = Instant.parse("2026-09-19T10:15:30Z");

    @Autowired
    private JsonMapper jsonMapper;

    private record User(long id, String name) {}

    @Test
    void singleResource() throws JSONException {
        assertJson(ApiResponse.success("User retrieved successfully", new User(1, "Jane Doe")), """
                {
                  "status": "success",
                  "message": "User retrieved successfully",
                  "data": { "id": 1, "name": "Jane Doe" },
                  "timestamp": "2026-09-19T10:15:30Z"
                }
                """);
    }

    @Test
    void paginatedList() throws JSONException {
        List<User> users = List.of(new User(1, "Jane Doe"), new User(2, "John Smith"));
        PageMetadata metadata = new PageMetadata(0, 10, 10, 100);

        assertJson(ApiResponse.success("Users retrieved successfully", users, metadata), """
                {
                  "status": "success",
                  "message": "Users retrieved successfully",
                  "data": [
                    { "id": 1, "name": "Jane Doe" },
                    { "id": 2, "name": "John Smith" }
                  ],
                  "metadata": { "currentPage": 0, "pageSize": 10, "totalPages": 10, "totalItems": 100 },
                  "timestamp": "2026-09-19T10:15:30Z"
                }
                """);
    }

    @Test
    void notFoundError() throws JSONException {
        assertJson(ApiResponse.error("E002", "User with id 42 not found", "/api/users/42"), """
                {
                  "status": "error",
                  "message": "User with id 42 not found",
                  "errorCode": "E002",
                  "data": null,
                  "path": "/api/users/42",
                  "timestamp": "2026-09-19T10:15:30Z"
                }
                """);
    }

    @Test
    void validationError() throws JSONException {
        List<ApiError> errors = List.of(
                new ApiError("email", "must be a well-formed email address"),
                new ApiError("name", "must not be blank"));

        assertJson(ApiResponse.error("E005", "Validation failed", errors, "/api/users"), """
                {
                  "status": "error",
                  "message": "Validation failed",
                  "errorCode": "E005",
                  "data": null,
                  "errors": [
                    { "field": "email", "message": "must be a well-formed email address" },
                    { "field": "name", "message": "must not be blank" }
                  ],
                  "path": "/api/users",
                  "timestamp": "2026-09-19T10:15:30Z"
                }
                """);
    }

    @Test
    void pageMetadataIsTakenFromThePage() {
        PageImpl<String> page = new PageImpl<>(List.of("a", "b"), PageRequest.of(1, 2), 5);

        assertThat(PageMetadata.from(page)).isEqualTo(new PageMetadata(1, 2, 3, 5));
    }

    // Strict comparison, so a missing or additional property fails the test.
    private void assertJson(ApiResponse<?> response, String expected) throws JSONException {
        ApiResponse<?> atFixedTime = new ApiResponse<>(response.status(), response.message(),
                response.errorCode(), response.data(), response.metadata(), response.errors(),
                response.path(), TIMESTAMP);

        JSONAssert.assertEquals(expected, jsonMapper.writeValueAsString(atFixedTime), JSONCompareMode.STRICT);
    }
}
