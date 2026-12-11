package dev.agentworkshq.os.projects.controller;

import dev.agentworkshq.os.projects.dto.CreateGoalRequest;
import dev.agentworkshq.os.projects.dto.GoalFilter;
import dev.agentworkshq.os.projects.dto.GoalListMetadata;
import dev.agentworkshq.os.projects.dto.GoalResponse;
import dev.agentworkshq.os.projects.entity.GoalHealth;
import dev.agentworkshq.os.projects.entity.GoalStatus;
import dev.agentworkshq.os.projects.service.GoalService;
import dev.agentworkshq.os.shared.dto.ApiResponse;
import dev.agentworkshq.os.shared.paging.Paging;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// The documentation annotation for responses is written out in full: the envelope has the same name.
@RestController
@RequestMapping("/api/products/{productId}/goals")
public class ProductGoalController {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final GoalService goalService;

    public ProductGoalController(GoalService goalService) {
        this.goalService = goalService;
    }

    @Operation(summary = "Create a goal of a product")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Goal created",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = GoalApiExamples.GOAL_CREATED)))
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
            description = "No such product in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.PRODUCT_NOT_FOUND)))
    @PostMapping
    public ResponseEntity<ApiResponse<GoalResponse>> create(@PathVariable Long productId,
                                                            @Valid @RequestBody CreateGoalRequest request) {
        GoalResponse created = goalService.create(productId, request);
        return ResponseEntity.created(URI.create("/api/goals/" + created.id()))
                .body(ApiResponse.success("Goal created successfully", created));
    }

    @Operation(summary = "List the goals of a product with their progress, filtered and sorted",
            description = "A health filter looks at the first 500 goals of the product in the chosen order. "
                    + "When the product has more, metadata.healthFilterTruncated is true.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Goals",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = GoalApiExamples.GOAL_LIST)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
            description = "Invalid filter, sort or page parameters",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = GoalApiExamples.INVALID_SORT)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "No such product in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.PRODUCT_NOT_FOUND)))
    @GetMapping
    public ResponseEntity<ApiResponse<List<GoalResponse>>> list(@PathVariable Long productId,
            @RequestParam(required = false) GoalStatus status,
            @RequestParam(required = false) Long ownerId,
            @RequestParam(required = false) GoalHealth health,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String direction,
            @RequestParam(defaultValue = Paging.DEFAULT_PAGE)
            @Min(value = 0, message = "E018") @Max(value = Paging.MAX_PAGE, message = "E018") int page,
            @RequestParam(defaultValue = Paging.DEFAULT_SIZE)
            @Min(value = 1, message = "E019") @Max(value = Paging.MAX_SIZE, message = "E019") int size) {
        GoalService.GoalPage result = goalService.list(productId, new GoalFilter(status, ownerId, health),
                sort, direction, PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.success("Goals retrieved successfully",
                result.page().getContent(), GoalListMetadata.from(result.page(), result.healthFilterTruncated())));
    }
}
