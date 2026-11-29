package dev.agentworkshq.os.projects.controller;

import dev.agentworkshq.os.projects.dto.TeamRequest;
import dev.agentworkshq.os.projects.dto.TeamResponse;
import dev.agentworkshq.os.projects.service.TeamService;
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
public class TeamController {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final TeamService teamService;

    public TeamController(TeamService teamService) {
        this.teamService = teamService;
    }

    @Operation(summary = "List the teams of a product")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Teams",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.TEAM_LIST)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid page parameters",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.INVALID_PAGE)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "No such product in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.PRODUCT_NOT_FOUND)))
    @GetMapping("/products/{productId}/teams")
    public ResponseEntity<ApiResponse<List<TeamResponse>>> list(
            @PathVariable Long productId,
            @RequestParam(defaultValue = Paging.DEFAULT_PAGE)
            @Min(value = 0, message = "E018") @Max(value = Paging.MAX_PAGE, message = "E018") int page,
            @RequestParam(defaultValue = Paging.DEFAULT_SIZE)
            @Min(value = 1, message = "E019") @Max(value = Paging.MAX_SIZE, message = "E019") int size) {
        Page<TeamResponse> result = teamService.list(productId, Paging.of(page, size));
        return ResponseEntity.ok(ApiResponse.success("Teams retrieved successfully",
                result.getContent(), PageMetadata.from(result)));
    }

    @Operation(summary = "Create a team in a product")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Team created",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.TEAM_CREATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.INVALID_BODY)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not allowed, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "No such product, or the lead is not in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.LEAD_OR_PRODUCT_NOT_FOUND)))
    @PostMapping("/products/{productId}/teams")
    public ResponseEntity<ApiResponse<TeamResponse>> create(@PathVariable Long productId,
                                                            @Valid @RequestBody TeamRequest request) {
        TeamResponse created = teamService.create(productId, request);
        return ResponseEntity.created(URI.create("/api/teams/" + created.id()))
                .body(ApiResponse.success("Team created successfully", created));
    }

    @Operation(summary = "Get a team")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Team",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.TEAM_RETRIEVED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "No such team in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.TEAM_NOT_FOUND)))
    @GetMapping("/teams/{id}")
    public ResponseEntity<ApiResponse<TeamResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Team retrieved successfully", teamService.get(id)));
    }

    @Operation(summary = "Replace the details of a team")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Team updated",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.TEAM_UPDATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.INVALID_BODY)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not allowed, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "No such team, or the lead is not in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.TEAM_NOT_FOUND)))
    @PutMapping("/teams/{id}")
    public ResponseEntity<ApiResponse<TeamResponse>> update(@PathVariable Long id,
                                                            @Valid @RequestBody TeamRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Team updated successfully", teamService.update(id, request)));
    }

    @Operation(summary = "Delete a team")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204",
            description = "Deleted", content = @Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not allowed, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "No such team in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.TEAM_NOT_FOUND)))
    @DeleteMapping("/teams/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        teamService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
