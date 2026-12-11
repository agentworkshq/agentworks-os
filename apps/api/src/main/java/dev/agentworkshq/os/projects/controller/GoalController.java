package dev.agentworkshq.os.projects.controller;

import dev.agentworkshq.os.projects.dto.GoalListMetadata;
import dev.agentworkshq.os.projects.dto.GoalResponse;
import dev.agentworkshq.os.projects.dto.UpdateGoalRequest;
import dev.agentworkshq.os.projects.service.GoalService;
import dev.agentworkshq.os.shared.dto.ApiResponse;
import dev.agentworkshq.os.shared.paging.Paging;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// The documentation annotation for responses is written out in full: the envelope has the same name.
@RestController
@RequestMapping("/api/goals")
public class GoalController {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final GoalService goalService;

    public GoalController(GoalService goalService) {
        this.goalService = goalService;
    }

    @Operation(summary = "List the active goals the caller owns, in every product of the organization")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Goals",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = GoalApiExamples.GOAL_LIST)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
            description = "Invalid sort or page parameters",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = GoalApiExamples.INVALID_SORT)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @GetMapping("/mine")
    public ResponseEntity<ApiResponse<List<GoalResponse>>> mine(
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String direction,
            @RequestParam(defaultValue = Paging.DEFAULT_PAGE)
            @Min(value = 0, message = "E018") @Max(value = Paging.MAX_PAGE, message = "E018") int page,
            @RequestParam(defaultValue = Paging.DEFAULT_SIZE)
            @Min(value = 1, message = "E019") @Max(value = Paging.MAX_SIZE, message = "E019") int size) {
        Page<GoalResponse> result = goalService.mine(sort, direction, PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.success("Goals retrieved successfully",
                result.getContent(), GoalListMetadata.from(result, false)));
    }

    @Operation(summary = "Get a goal with its progress and health")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Goal",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = GoalApiExamples.GOAL_RETRIEVED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "No such goal in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = GoalApiExamples.GOAL_NOT_FOUND)))
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<GoalResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Goal retrieved successfully", goalService.get(id)));
    }

    @Operation(summary = "Replace the details and the status of a goal")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Goal updated",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = GoalApiExamples.GOAL_UPDATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
            description = "Invalid input, owner or dates",
            content = @Content(mediaType = JSON, examples = {
                    @ExampleObject(name = "invalid input", value = GoalApiExamples.INVALID_GOAL),
                    @ExampleObject(name = "invalid owner", value = GoalApiExamples.INVALID_OWNER),
                    @ExampleObject(name = "dates out of order", value = GoalApiExamples.INVALID_DATES)}))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not allowed, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "No such goal in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = GoalApiExamples.GOAL_NOT_FOUND)))
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<GoalResponse>> update(@PathVariable Long id,
                                                            @Valid @RequestBody UpdateGoalRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Goal updated successfully", goalService.update(id, request)));
    }

    @Operation(summary = "Delete a goal. Its tasks are kept and no longer belong to any goal")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Deleted", content = @Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not allowed, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "No such goal in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = GoalApiExamples.GOAL_NOT_FOUND)))
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        goalService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
