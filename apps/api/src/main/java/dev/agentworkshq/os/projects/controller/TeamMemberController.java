package dev.agentworkshq.os.projects.controller;

import dev.agentworkshq.os.projects.dto.TeamMemberRequest;
import dev.agentworkshq.os.projects.dto.TeamMemberResponse;
import dev.agentworkshq.os.projects.service.TeamMemberService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// The documentation annotation for responses is written out in full: the envelope has the same name.
@RestController
@RequestMapping("/api/teams/{id}/members")
public class TeamMemberController {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final TeamMemberService teamMemberService;

    public TeamMemberController(TeamMemberService teamMemberService) {
        this.teamMemberService = teamMemberService;
    }

    @Operation(summary = "List the members of a team")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Team members",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.MEMBER_LIST)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid page parameters",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.INVALID_PAGE)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "No such team in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.TEAM_NOT_FOUND)))
    @GetMapping
    public ResponseEntity<ApiResponse<List<TeamMemberResponse>>> list(
            @PathVariable Long id,
            @RequestParam(defaultValue = Paging.DEFAULT_PAGE)
            @Min(value = 0, message = "E018") @Max(value = Paging.MAX_PAGE, message = "E018") int page,
            @RequestParam(defaultValue = Paging.DEFAULT_SIZE)
            @Min(value = 1, message = "E019") @Max(value = Paging.MAX_SIZE, message = "E019") int size) {
        Page<TeamMemberResponse> result = teamMemberService.list(id, Paging.of(page, size));
        return ResponseEntity.ok(ApiResponse.success("Team members retrieved successfully",
                result.getContent(), PageMetadata.from(result)));
    }

    @Operation(summary = "Add an organization member to a team")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Member added",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.MEMBER_ADDED)))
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
            description = "No such team, or the user is not in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.TEAM_NOT_FOUND)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Already a member",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.ALREADY_MEMBER)))
    @PostMapping
    public ResponseEntity<ApiResponse<TeamMemberResponse>> add(@PathVariable Long id,
                                                               @Valid @RequestBody TeamMemberRequest request) {
        TeamMemberResponse added = teamMemberService.add(id, request);
        return ResponseEntity.created(URI.create("/api/teams/" + id + "/members"))
                .body(ApiResponse.success("Team member added successfully", added));
    }

    @Operation(summary = "Remove a member from a team")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204",
            description = "Deleted", content = @Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
            description = "The user id is missing or invalid",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.INVALID_USER_ID)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not allowed, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No such team or member",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.MEMBER_NOT_FOUND)))
    @DeleteMapping
    public ResponseEntity<ApiResponse<Void>> remove(@PathVariable Long id, @RequestParam Long userId) {
        teamMemberService.remove(id, userId);
        return ResponseEntity.noContent().build();
    }
}
