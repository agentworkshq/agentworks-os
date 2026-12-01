package dev.agentworkshq.os.projects.controller;

import dev.agentworkshq.os.projects.dto.MemberTeamRequest;
import dev.agentworkshq.os.projects.dto.TeamMemberResponse;
import dev.agentworkshq.os.projects.service.MemberTeamService;
import dev.agentworkshq.os.shared.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// The documentation annotation for responses is written out in full: the envelope has the same name.
@RestController
@RequestMapping("/api/members/{userId}/team")
public class MemberTeamController {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final MemberTeamService memberTeamService;

    public MemberTeamController(MemberTeamService memberTeamService) {
        this.memberTeamService = memberTeamService;
    }

    @Operation(summary = "Put a member on a team and optionally take them off another (administrators)")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
            description = "The membership of the target team",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.MEMBER_MOVED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.INVALID_BODY)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not an administrator, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "No such team in the organization, no such active member, or the member is not on "
                    + "the source team",
            content = @Content(mediaType = JSON, examples = {
                    @ExampleObject(name = "member", value = ProjectApiExamples.MOVE_NOT_FOUND),
                    @ExampleObject(name = "team", value = ProjectApiExamples.TEAM_NOT_FOUND),
                    @ExampleObject(name = "notOnSourceTeam", value = ProjectApiExamples.MEMBER_NOT_FOUND)}))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409",
            description = "Already a member of the target team",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.ALREADY_MEMBER)))
    @PutMapping
    public ResponseEntity<ApiResponse<TeamMemberResponse>> move(@PathVariable Long userId,
                                                                @Valid @RequestBody MemberTeamRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Team member moved successfully",
                memberTeamService.move(userId, request)));
    }
}
