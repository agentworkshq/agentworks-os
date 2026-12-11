package dev.agentworkshq.os.projects.controller;

import dev.agentworkshq.os.projects.dto.MoveTaskRequest;
import dev.agentworkshq.os.projects.dto.TaskFilter;
import dev.agentworkshq.os.projects.dto.TaskResponse;
import dev.agentworkshq.os.projects.dto.UpdateTaskRequest;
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
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// The documentation annotation for responses is written out in full: the envelope has the same name.
@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @Operation(summary = "List the tasks assigned to the caller, filtered and sorted")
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
    @GetMapping("/mine")
    public ResponseEntity<ApiResponse<List<TaskResponse>>> mine(
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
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
        Page<TaskResponse> result = taskService.mine(
                new TaskFilter(status, priority, null, teamId, goalId, dueBefore, overdue, search),
                sort, direction, PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.success("Tasks retrieved successfully",
                result.getContent(), PageMetadata.from(result)));
    }


    @Operation(summary = "Get a task")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Task",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = TaskApiExamples.TASK_RETRIEVED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No such task in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = TaskApiExamples.TASK_NOT_FOUND)))
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TaskResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Task retrieved successfully", taskService.get(id)));
    }


    @Operation(summary = "Replace the details of a task")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Task updated",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = TaskApiExamples.TASK_UPDATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
            description = "Invalid input, assignee, team or goal",
            content = @Content(mediaType = JSON, examples = {
                    @ExampleObject(name = "invalid assignee", value = TaskApiExamples.INVALID_ASSIGNEE),
                    @ExampleObject(name = "goal of another product", value = TaskApiExamples.GOAL_OF_OTHER_PRODUCT)}))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Not allowed, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No such task, team or goal in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = TaskApiExamples.TASK_NOT_FOUND)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "The goal is archived",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = TaskApiExamples.GOAL_ARCHIVED)))
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<TaskResponse>> update(@PathVariable Long id,
                                                            @Valid @RequestBody UpdateTaskRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Task updated successfully", taskService.update(id, request)));
    }


    @Operation(summary = "Move a task to a place in a column")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Task moved",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = TaskApiExamples.TASK_MOVED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = TaskApiExamples.INVALID_TASK)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Not allowed, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No such task in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = TaskApiExamples.TASK_NOT_FOUND)))
    @PatchMapping("/{id}/move")
    public ResponseEntity<ApiResponse<TaskResponse>> move(@PathVariable Long id,
                                                          @Valid @RequestBody MoveTaskRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Task moved successfully", taskService.move(id, request)));
    }


    @Operation(summary = "Delete a task")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Deleted", content = @Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Not allowed, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No such task in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = TaskApiExamples.TASK_NOT_FOUND)))
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        taskService.delete(id);
        return ResponseEntity.noContent().build();
    }

}
