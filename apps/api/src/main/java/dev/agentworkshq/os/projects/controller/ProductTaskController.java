package dev.agentworkshq.os.projects.controller;

import dev.agentworkshq.os.projects.dto.BoardResponse;
import dev.agentworkshq.os.projects.dto.CreateTaskRequest;
import dev.agentworkshq.os.projects.dto.TaskFilter;
import dev.agentworkshq.os.projects.dto.TaskResponse;
import dev.agentworkshq.os.projects.entity.TaskPriority;
import dev.agentworkshq.os.projects.entity.TaskStatus;
import dev.agentworkshq.os.projects.service.TaskService;
import dev.agentworkshq.os.shared.dto.ApiResponse;
import dev.agentworkshq.os.shared.dto.PageMetadata;
import dev.agentworkshq.os.shared.paging.Paging;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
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
@RequestMapping("/api/products/{productId}")
public class ProductTaskController {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final TaskService taskService;

    public ProductTaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @Operation(summary = "Create a task at the end of its column")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Task created",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = TaskApiExamples.TASK_CREATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
            description = "Invalid input, or a goal of another product",
            content = @Content(mediaType = JSON, examples = {
                    @ExampleObject(name = "invalid input", value = TaskApiExamples.INVALID_TASK),
                    @ExampleObject(name = "goal of another product", value = TaskApiExamples.GOAL_OF_OTHER_PRODUCT)}))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Not allowed, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No such product, team or goal in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.PRODUCT_NOT_FOUND)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "The goal is archived",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = TaskApiExamples.GOAL_ARCHIVED)))
    @PostMapping("/tasks")
    public ResponseEntity<ApiResponse<TaskResponse>> create(@PathVariable Long productId,
                                                            @Valid @RequestBody CreateTaskRequest request) {
        TaskResponse created = taskService.create(productId, request);
        return ResponseEntity.created(URI.create("/api/tasks/" + created.id()))
                .body(ApiResponse.success("Task created successfully", created));
    }


    @Operation(summary = "List the tasks of a product, filtered and sorted")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Tasks",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = TaskApiExamples.TASK_LIST)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid filter, sort or page parameters",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = TaskApiExamples.INVALID_SORT)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No such product in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.PRODUCT_NOT_FOUND)))
    @GetMapping("/tasks")
    public ResponseEntity<ApiResponse<List<TaskResponse>>> list(@PathVariable Long productId,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false) Long assigneeId,
            @RequestParam(required = false) Long teamId,
            @RequestParam(required = false) Long goalId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueBefore,
            @RequestParam(required = false) Boolean overdue,
            @RequestParam(required = false) @Size(max = 200) String search,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String direction,
            @RequestParam(defaultValue = Paging.DEFAULT_PAGE)
            @Min(value = 0, message = "E018") @Max(value = Paging.MAX_PAGE, message = "E018") int page,
            @RequestParam(defaultValue = Paging.DEFAULT_SIZE)
            @Min(value = 1, message = "E019") @Max(value = Paging.MAX_SIZE, message = "E019") int size) {
        Page<TaskResponse> result = taskService.list(productId,
                new TaskFilter(status, priority, assigneeId, teamId, goalId, dueBefore, overdue, search),
                sort, direction, PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.success("Tasks retrieved successfully",
                result.getContent(), PageMetadata.from(result)));
    }


    @Operation(summary = "Get the tasks of a product grouped by status, at most 500")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Board",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = TaskApiExamples.BOARD)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No such product in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.PRODUCT_NOT_FOUND)))
    @GetMapping("/board")
    public ResponseEntity<ApiResponse<BoardResponse>> board(@PathVariable Long productId,
            @RequestParam(required = false) Long goalId) {
        TaskService.Board board = taskService.board(productId, goalId);
        return ResponseEntity.ok(ApiResponse.success("Board retrieved successfully", board.data(), board.metadata()));
    }

}
