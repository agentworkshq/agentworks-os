package dev.agentworkshq.os.projects.controller;

import dev.agentworkshq.os.projects.dto.AiTaskSuggestionsRequest;
import dev.agentworkshq.os.projects.dto.TaskSuggestion;
import dev.agentworkshq.os.projects.dto.TaskSummaryResponse;
import dev.agentworkshq.os.projects.service.ProjectAiService;
import dev.agentworkshq.os.shared.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// The documentation annotation for responses is written out in full: the envelope has the same name.
@RestController
@RequestMapping("/api")
public class ProjectAiController {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final ProjectAiService aiService;

    public ProjectAiController(ProjectAiService aiService) {
        this.aiService = aiService;
    }

    @Operation(summary = "Ask the AI for task ideas for a goal (administrators and leads)",
            description = "Returns suggestions only; nothing is stored. Create the tasks you want with the usual "
                    + "endpoint. Sent to the AI: the product name, the goal title and description, the optional "
                    + "focus, and the titles of up to 30 tasks already on the goal. The call counts against the "
                    + "AI limits of the caller and of the organization.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Suggestions",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectAiApiExamples.SUGGESTIONS)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
            description = "The focus is longer than 300 characters or the count is not from 1 to 8",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectAiApiExamples.INVALID_REQUEST)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not an administrator or lead, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "No such goal in the organization, or AI is not configured",
            content = @Content(mediaType = JSON, examples = {
                    @ExampleObject(name = "no such goal", value = ProjectAiApiExamples.GOAL_NOT_FOUND),
                    @ExampleObject(name = "AI is off", value = ProjectAiApiExamples.NOT_CONFIGURED)}))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429",
            description = "A limit is reached. Retry-After tells how long to wait when it is known",
            content = @Content(mediaType = JSON, examples = {
                    @ExampleObject(name = "user limit", value = ProjectAiApiExamples.USER_LIMIT),
                    @ExampleObject(name = "organization limit", value = ProjectAiApiExamples.ORG_LIMIT)}))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502",
            description = "The AI sent an answer that cannot be used",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectAiApiExamples.UNUSABLE_ANSWER)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503",
            description = "The AI provider did not answer, or the AI setup is wrong",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectAiApiExamples.PROVIDER_UNAVAILABLE)))
    @PostMapping("/goals/{id}/ai/task-suggestions")
    public ResponseEntity<ApiResponse<List<TaskSuggestion>>> suggestTasks(@PathVariable Long id,
            @RequestBody(required = false) @Valid AiTaskSuggestionsRequest request) {
        ProjectAiService.Suggestions result = aiService.suggestTasks(id, request);
        return ResponseEntity.ok(ApiResponse.success("Task suggestions created successfully",
                result.suggestions(), result.metadata()));
    }

    @Operation(summary = "Ask the AI to summarize a task",
            description = "Returns the summary only; nothing is stored. Sent to the AI: the task title, "
                    + "description, status, priority and due date, and up to the latest 30 comments, with their "
                    + "authors replaced by labels such as Person A. The call counts against the AI limits of the "
                    + "caller and of the organization.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Summary",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectAiApiExamples.SUMMARY)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
            description = "The task has no description and no comments",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectAiApiExamples.NOTHING_TO_SUMMARIZE)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "No such task in the organization, or AI is not configured",
            content = @Content(mediaType = JSON, examples = {
                    @ExampleObject(name = "no such task", value = ProjectAiApiExamples.TASK_NOT_FOUND),
                    @ExampleObject(name = "AI is off", value = ProjectAiApiExamples.NOT_CONFIGURED)}))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429",
            description = "A limit is reached. Retry-After tells how long to wait when it is known",
            content = @Content(mediaType = JSON, examples = {
                    @ExampleObject(name = "user limit", value = ProjectAiApiExamples.USER_LIMIT),
                    @ExampleObject(name = "organization limit", value = ProjectAiApiExamples.ORG_LIMIT)}))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502",
            description = "The AI sent an answer that cannot be used",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectAiApiExamples.UNUSABLE_ANSWER)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503",
            description = "The AI provider did not answer, or the AI setup is wrong",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectAiApiExamples.PROVIDER_UNAVAILABLE)))
    @PostMapping("/tasks/{id}/ai/summary")
    public ResponseEntity<ApiResponse<TaskSummaryResponse>> summarize(@PathVariable Long id) {
        ProjectAiService.Summary result = aiService.summarize(id);
        return ResponseEntity.ok(ApiResponse.success("Task summary created successfully", result.summary(),
                result.metadata()));
    }
}
