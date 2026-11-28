package dev.agentworkshq.os.shared.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

// Security filters are left out: this test covers what happens once a request reaches a controller.
@WebMvcTest(controllers = {ControllerExceptionHandlerTest.FailingController.class,
        ControllerExceptionHandlerTest.ValidatedController.class})
@AutoConfigureMockMvc(addFilters = false)
@Import({ControllerExceptionHandlerTest.FailingController.class,
        ControllerExceptionHandlerTest.ValidatedController.class})
@ExtendWith(OutputCaptureExtension.class)
class ControllerExceptionHandlerTest {

    private static final String SECRET = "internal detail that must stay private";

    @Autowired
    private MockMvc mockMvc;

    record SampleRequest(@NotBlank String name, @Email String email) {}

    @RestController
    static class FailingController {

        @GetMapping("/test/not-found")
        ResponseEntity<ApiResponse<Void>> notFound() {
            throw new ResourceNotFoundException(ErrorMessages.E001);
        }

        @GetMapping("/test/conflict")
        ResponseEntity<ApiResponse<Void>> conflict() {
            throw new ResourceAlreadyExistException(ErrorMessages.E002);
        }

        @GetMapping("/test/unauthorized")
        ResponseEntity<ApiResponse<Void>> unauthorized() {
            throw new UnauthorizedException(ErrorMessages.E003);
        }

        @GetMapping("/test/forbidden")
        ResponseEntity<ApiResponse<Void>> forbidden() {
            throw new ForbiddenException(ErrorMessages.E004);
        }

        @GetMapping("/test/service-failure")
        ResponseEntity<ApiResponse<Void>> serviceFailure() {
            throw new ServiceException(ErrorMessages.E007);
        }

        @GetMapping("/test/access-denied")
        ResponseEntity<ApiResponse<Void>> accessDenied() {
            throw new AccessDeniedException(SECRET);
        }

        @GetMapping("/test/bad-credentials")
        ResponseEntity<ApiResponse<Void>> badCredentials() {
            throw new BadCredentialsException(SECRET);
        }

        @GetMapping("/test/unexpected")
        ResponseEntity<ApiResponse<Void>> unexpected() {
            throw new IllegalStateException(SECRET);
        }

        @GetMapping("/test/unavailable")
        ResponseEntity<ApiResponse<Void>> unavailable() {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, SECRET);
        }

        @PostMapping(path = "/test/samples", consumes = MediaType.APPLICATION_JSON_VALUE)
        ResponseEntity<ApiResponse<Void>> create(@Valid @RequestBody SampleRequest request) {
            return ResponseEntity.ok(ApiResponse.success("Created", null));
        }

        @GetMapping("/test/items/{id}")
        ResponseEntity<ApiResponse<Void>> item(@PathVariable @Positive(message = "E005") Long id) {
            return ResponseEntity.ok(ApiResponse.success("Found", null));
        }

        @GetMapping("/test/unknown-code")
        ResponseEntity<ApiResponse<Void>> unknownCode(
                @RequestParam @Positive(message = "NOT_A_CODE") int size) {
            return ResponseEntity.ok(ApiResponse.success("Found", null));
        }

        @GetMapping(path = "/test/json-only", produces = MediaType.APPLICATION_JSON_VALUE)
        ResponseEntity<ApiResponse<Void>> jsonOnly() {
            return ResponseEntity.ok(ApiResponse.success("Found", null));
        }
    }

    @Validated
    @RestController
    static class ValidatedController {

        @GetMapping("/test/validated/unknown-code")
        public ResponseEntity<ApiResponse<Void>> unknownCode(
                @RequestParam @Positive(message = "NOT_A_CODE") int size) {
            return ResponseEntity.ok(ApiResponse.success("Found", null));
        }

        @GetMapping("/test/validated/default-message")
        public ResponseEntity<ApiResponse<Void>> defaultMessage(@RequestParam @Positive int size) {
            return ResponseEntity.ok(ApiResponse.success("Found", null));
        }

        @GetMapping("/test/validated/known-code")
        public ResponseEntity<ApiResponse<Void>> knownCode(
                @RequestParam @Positive(message = "E006") int size) {
            return ResponseEntity.ok(ApiResponse.success("Found", null));
        }
    }

    @ParameterizedTest
    @CsvSource({
            "/test/not-found,       404, E001, Resource not found",
            "/test/conflict,        409, E002, Resource already exists",
            "/test/unauthorized,    401, E003, Authentication required",
            "/test/forbidden,       403, E004, Access denied",
            "/test/service-failure, 500, E007, An unexpected error occurred",
            "/test/access-denied,   403, E004, Access denied",
            "/test/bad-credentials, 401, E003, Authentication required",
            "/test/unknown-route,   404, E001, Resource not found"
    })
    void errorsUseTheEnvelope(String path, int httpStatus, String code, String message) throws Exception {
        assertError(mockMvc.perform(get(path)), httpStatus, code, path)
                .andExpect(jsonPath("$.message").value(message))
                .andExpect(content().string(not(containsString(SECRET))));
    }

    @Test
    void invalidBodyListsEveryField() throws Exception {
        ResultActions result = mockMvc.perform(post("/test/samples")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"\", \"email\": \"nobody\"}"));

        assertError(result, 400, "E005", "/test/samples")
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("name", "email")))
                .andExpect(jsonPath("$.errors[*].message").value(containsInAnyOrder(
                        "must not be blank", "must be a well-formed email address")));
    }

    @Test
    void constraintNamingACodeUsesThatCodeAndHidesItFromTheMessage() throws Exception {
        assertError(mockMvc.perform(get("/test/items/-1")), 400, "E005", "/test/items/-1")
                .andExpect(jsonPath("$.errors[0].field").value("id"))
                .andExpect(jsonPath("$.errors[0].message").value("Validation failed"));
    }

    @Test
    void unknownConstraintMessageFallsBackToValidationCode() throws Exception {
        assertError(mockMvc.perform(get("/test/unknown-code?size=0")), 400, "E005", "/test/unknown-code")
                .andExpect(jsonPath("$.errors[0].field").value("size"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/test/validated/unknown-code", "/test/validated/default-message"})
    void validatedClassFallsBackToValidationCode(String path) throws Exception {
        assertError(mockMvc.perform(get(path).param("size", "0")), 400, "E005", path)
                .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    @Test
    void validatedClassUsesTheNamedCode() throws Exception {
        String path = "/test/validated/known-code";

        assertError(mockMvc.perform(get(path).param("size", "0")), 400, "E006", path);
    }

    @Test
    void wrongMethodIs405() throws Exception {
        assertError(mockMvc.perform(post("/test/not-found")), 405, "E008", "/test/not-found")
                .andExpect(header().string("Allow", "GET"));
    }

    @Test
    void wrongContentTypeIs415() throws Exception {
        ResultActions result = mockMvc.perform(post("/test/samples")
                .contentType(MediaType.TEXT_PLAIN)
                .content("name"));

        assertError(result, 415, "E009", "/test/samples");
    }

    @Test
    void unacceptableResponseTypeStays406() throws Exception {
        ResultActions result = mockMvc.perform(get("/test/json-only").accept(MediaType.TEXT_PLAIN));

        assertError(result, 406, "E006", "/test/json-only");
    }

    @Test
    void missingParameterIs400() throws Exception {
        assertError(mockMvc.perform(get("/test/unknown-code")), 400, "E005", "/test/unknown-code")
                .andExpect(jsonPath("$.errors[0].field").value("size"))
                .andExpect(jsonPath("$.errors[0].message").value("is required"));
    }

    @Test
    void parameterOfTheWrongTypeIs400() throws Exception {
        assertError(mockMvc.perform(get("/test/items/abc")), 400, "E005", "/test/items/abc")
                .andExpect(jsonPath("$.errors[0].field").value("id"))
                .andExpect(content().string(not(containsString("java."))));
    }

    @Test
    void malformedJsonIs400WithoutParserDetails() throws Exception {
        ResultActions result = mockMvc.perform(post("/test/samples")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": "));

        assertError(result, 400, "E006", "/test/samples")
                .andExpect(jsonPath("$.message").value("Malformed request"))
                .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @Test
    void unexpectedExceptionIs500WithGenericMessageAndLoggedStackTrace(CapturedOutput output) throws Exception {
        assertError(mockMvc.perform(get("/test/unexpected")), 500, "E007", "/test/unexpected")
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"))
                .andExpect(content().string(not(containsString(SECRET))));

        assertThat(output).contains("ERROR", "java.lang.IllegalStateException", "\tat ");
    }

    @Test
    void frameworkServerErrorKeepsItsStatusAndHidesTheReason() throws Exception {
        assertError(mockMvc.perform(get("/test/unavailable")), 503, "E007", "/test/unavailable")
                .andExpect(content().string(not(containsString(SECRET))));
    }

    @Test
    void clientErrorIsLoggedAsWarningWithoutStackTrace(CapturedOutput output) throws Exception {
        mockMvc.perform(get("/test/not-found")).andExpect(status().isNotFound());

        assertThat(output).contains("WARN", "E001 (404) on GET /test/not-found")
                .doesNotContain("\tat ");
    }

    private static ResultActions assertError(ResultActions result, int httpStatus, String code, String path)
            throws Exception {
        return result.andExpect(status().is(httpStatus))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.errorCode").value(code))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }
}
