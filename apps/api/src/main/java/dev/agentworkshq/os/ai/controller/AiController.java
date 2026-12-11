package dev.agentworkshq.os.ai.controller;

import dev.agentworkshq.os.ai.dto.AiPingResponse;
import dev.agentworkshq.os.ai.dto.AiStatusResponse;
import dev.agentworkshq.os.ai.service.AiService;
import dev.agentworkshq.os.shared.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// The documentation annotation for responses is written out in full: the envelope has the same name.
@RestController
@RequestMapping("/api/ai")
public class AiController {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final AiService aiService;

    public AiController(AiService aiService) {
        this.aiService = aiService;
    }

    @Operation(summary = "Tell whether AI is configured",
            description = "Everyone learns whether AI is on. Administrators also get the model name and the calls "
                    + "their organization has left today (UTC); the counts are kept in memory and start again after a "
                    + "restart.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "AI status",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = {
                    @ExampleObject(name = "administrator", value = AiApiExamples.STATUS_ADMIN),
                    @ExampleObject(name = "other member", value = AiApiExamples.STATUS_MEMBER)}))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AiApiExamples.UNAUTHENTICATED)))
    @GetMapping("/status")
    public ResponseEntity<ApiResponse<AiStatusResponse>> status() {
        return ResponseEntity.ok(ApiResponse.success("AI status retrieved successfully", aiService.status()));
    }

    @Operation(summary = "Test the AI setup (administrators only)",
            description = "Sends a tiny fixed prompt to the provider. The call counts against the per-user and the "
                    + "daily organization limit.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "The provider answered",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AiApiExamples.PING)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AiApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not an administrator, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AiApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "AI is not configured",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AiApiExamples.NOT_CONFIGURED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429",
            description = "The caller's limit, the organization's daily limit or the provider's limit is reached. "
                    + "Retry-After tells how many seconds to wait when it is known",
            content = @Content(mediaType = JSON, examples = {
                    @ExampleObject(name = "user limit", value = AiApiExamples.USER_LIMIT),
                    @ExampleObject(name = "organization limit", value = AiApiExamples.ORG_LIMIT),
                    @ExampleObject(name = "provider busy", value = AiApiExamples.PROVIDER_BUSY)}))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502",
            description = "The provider sent an answer that cannot be used",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AiApiExamples.UNUSABLE_ANSWER)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503",
            description = "The provider did not answer, or the setup is wrong (key or model)",
            content = @Content(mediaType = JSON, examples = {
                    @ExampleObject(name = "provider unavailable", value = AiApiExamples.PROVIDER_UNAVAILABLE),
                    @ExampleObject(name = "setup problem", value = AiApiExamples.SETUP_PROBLEM)}))
    @PostMapping("/ping")
    public ResponseEntity<ApiResponse<AiPingResponse>> ping() {
        return ResponseEntity.ok(ApiResponse.success("AI is working", aiService.ping()));
    }
}
