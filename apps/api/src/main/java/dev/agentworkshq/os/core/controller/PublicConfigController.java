package dev.agentworkshq.os.core.controller;

import dev.agentworkshq.os.core.dto.PublicConfigResponse;
import dev.agentworkshq.os.shared.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// The documentation annotation for responses is written out in full: the envelope has the same name.
@RestController
@RequestMapping("/api/public")
public class PublicConfigController {

    private static final String EXAMPLE = """
            {"status": "success", "message": "Configuration retrieved successfully",
             "data": {"signupEnabled": true}, "timestamp": "2026-09-19T10:15:30Z"}""";

    private final boolean signupEnabled;

    public PublicConfigController(@Value("${app.signup-enabled}") boolean signupEnabled) {
        this.signupEnabled = signupEnabled;
    }

    @Operation(summary = "Get the settings needed before logging in")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Settings",
            useReturnTypeSchema = true,
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    examples = @ExampleObject(name = "example", value = EXAMPLE)))
    @GetMapping("/config")
    public ResponseEntity<ApiResponse<PublicConfigResponse>> config() {
        return ResponseEntity.ok(ApiResponse.success("Configuration retrieved successfully",
                new PublicConfigResponse(signupEnabled)));
    }
}
