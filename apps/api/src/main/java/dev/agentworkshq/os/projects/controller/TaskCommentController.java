package dev.agentworkshq.os.projects.controller;

import dev.agentworkshq.os.projects.dto.CommentRequest;
import dev.agentworkshq.os.projects.dto.CommentResponse;
import dev.agentworkshq.os.projects.service.TaskCommentService;
import dev.agentworkshq.os.shared.dto.ApiResponse;
import dev.agentworkshq.os.shared.dto.PageMetadata;
import dev.agentworkshq.os.shared.paging.Paging;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// The documentation annotation for responses is written out in full: the envelope has the same name.
@RestController
@RequestMapping("/api")
public class TaskCommentController {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final TaskCommentService commentService;

    public TaskCommentController(TaskCommentService commentService) {
        this.commentService = commentService;
    }

    @Operation(summary = "Add a comment to a task")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Comment added",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = CommentApiExamples.COMMENT_CREATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = CommentApiExamples.INVALID_COMMENT)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Not allowed, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No such task in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = TaskApiExamples.TASK_NOT_FOUND)))
    @PostMapping("/tasks/{id}/comments")
    public ResponseEntity<ApiResponse<CommentResponse>> add(@PathVariable Long id,
                                                            @Valid @RequestBody CommentRequest request) {
        CommentResponse created = commentService.add(id, request);
        return ResponseEntity.created(URI.create("/api/comments/" + created.id()))
                .body(ApiResponse.success("Comment added successfully", created));
    }


    @Operation(summary = "List the comments of a task, oldest first")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Comments",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = CommentApiExamples.COMMENT_LIST)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid page parameters",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.INVALID_PAGE)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No such task in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = TaskApiExamples.TASK_NOT_FOUND)))
    @GetMapping("/tasks/{id}/comments")
    public ResponseEntity<ApiResponse<List<CommentResponse>>> list(@PathVariable Long id,
            @RequestParam(defaultValue = Paging.DEFAULT_PAGE)
            @Min(value = 0, message = "E018") @Max(value = Paging.MAX_PAGE, message = "E018") int page,
            @RequestParam(defaultValue = Paging.DEFAULT_SIZE)
            @Min(value = 1, message = "E019") @Max(value = Paging.MAX_SIZE, message = "E019") int size) {
        Page<CommentResponse> result = commentService.list(id, PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.success("Comments retrieved successfully",
                result.getContent(), PageMetadata.from(result)));
    }


    @Operation(summary = "Replace the text of a comment. Only its author may")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Comment updated",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = CommentApiExamples.COMMENT_UPDATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = CommentApiExamples.INVALID_COMMENT)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Not allowed, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No such comment in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = CommentApiExamples.COMMENT_NOT_FOUND)))
    @PutMapping("/comments/{id}")
    public ResponseEntity<ApiResponse<CommentResponse>> edit(@PathVariable Long id,
                                                             @Valid @RequestBody CommentRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Comment updated successfully", commentService.edit(id, request)));
    }


    @Operation(summary = "Delete a comment. Its author and administrators may")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Deleted", content = @Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Not allowed, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No such comment in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = CommentApiExamples.COMMENT_NOT_FOUND)))
    @DeleteMapping("/comments/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        commentService.delete(id);
        return ResponseEntity.noContent().build();
    }

}
