package dev.agentworkshq.os.core.controller;

import dev.agentworkshq.os.core.dto.MemberResponse;
import dev.agentworkshq.os.core.dto.RoleChangeRequest;
import dev.agentworkshq.os.core.dto.StatusChangeRequest;
import dev.agentworkshq.os.core.service.MemberAdminService;
import dev.agentworkshq.os.core.service.MemberService;
import dev.agentworkshq.os.shared.dto.ApiResponse;
import dev.agentworkshq.os.shared.dto.PageMetadata;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// The documentation annotation for responses is written out in full: the envelope has the same name.
@RestController
@RequestMapping("/api/members")
public class MemberController {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final MemberService memberService;
    private final MemberAdminService memberAdminService;

    public MemberController(MemberService memberService, MemberAdminService memberAdminService) {
        this.memberService = memberService;
        this.memberAdminService = memberAdminService;
    }

    @Operation(summary = "List the members of the organization, active or not")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Members",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = MemberApiExamples.MEMBER_LIST)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid page parameters",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = MemberApiExamples.INVALID_PAGE)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = MemberApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not an active member of an organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = MemberApiExamples.NO_ORGANIZATION)))
    @GetMapping
    public ResponseEntity<ApiResponse<List<MemberResponse>>> list(
            @RequestParam(defaultValue = Paging.DEFAULT_PAGE)
            @Min(value = 0, message = "E018") @Max(value = Paging.MAX_PAGE, message = "E018") int page,
            @RequestParam(defaultValue = Paging.DEFAULT_SIZE)
            @Min(value = 1, message = "E019") @Max(value = Paging.MAX_SIZE, message = "E019") int size) {
        Page<MemberResponse> result = memberService.list(PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.success("Members retrieved successfully",
                result.getContent(), PageMetadata.from(result)));
    }

    @Operation(summary = "Change the role of a member (administrators)")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Role changed",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = MemberApiExamples.MEMBER)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = MemberApiExamples.INVALID_BODY)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = MemberApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not an administrator, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = MemberApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "No such member in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = MemberApiExamples.NOT_FOUND)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409",
            description = "Would leave no administrator, or demote the owner",
            content = @Content(mediaType = JSON, examples = {
                    @ExampleObject(name = "lastAdministrator", value = MemberApiExamples.LAST_ADMIN),
                    @ExampleObject(name = "owner", value = MemberApiExamples.OWNER_PROTECTED)}))
    @PatchMapping("/{userId}/role")
    public ResponseEntity<ApiResponse<MemberResponse>> changeRole(@PathVariable Long userId,
                                                                  @Valid @RequestBody RoleChangeRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Member updated successfully",
                memberAdminService.changeRole(userId, request.role())));
    }

    @Operation(summary = "Activate or deactivate the membership of a person (administrators)")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Status changed",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = MemberApiExamples.MEMBER)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = MemberApiExamples.INVALID_BODY)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = MemberApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not an administrator, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = MemberApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "No such member in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = MemberApiExamples.NOT_FOUND)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409",
            description = "Would leave no administrator, affects the owner or the caller, or the person "
                    + "has joined another organization",
            content = @Content(mediaType = JSON, examples = {
                    @ExampleObject(name = "lastAdministrator", value = MemberApiExamples.LAST_ADMIN),
                    @ExampleObject(name = "owner", value = MemberApiExamples.OWNER_PROTECTED),
                    @ExampleObject(name = "yourself", value = MemberApiExamples.OWN_MEMBERSHIP),
                    @ExampleObject(name = "otherOrganization", value = MemberApiExamples.OTHER_ORGANIZATION)}))
    @PatchMapping("/{userId}/status")
    public ResponseEntity<ApiResponse<MemberResponse>> changeStatus(
            @PathVariable Long userId, @Valid @RequestBody StatusChangeRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Member updated successfully",
                memberAdminService.changeStatus(userId, request.active())));
    }

    @Operation(summary = "Remove a person from the organization (administrators)")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Removed",
            content = @Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = MemberApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not an administrator, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = MemberApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "No such member in the organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = MemberApiExamples.NOT_FOUND)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409",
            description = "Would leave no administrator, or affects the owner or the caller",
            content = @Content(mediaType = JSON, examples = {
                    @ExampleObject(name = "lastAdministrator", value = MemberApiExamples.LAST_ADMIN),
                    @ExampleObject(name = "owner", value = MemberApiExamples.OWNER_PROTECTED),
                    @ExampleObject(name = "yourself", value = MemberApiExamples.OWN_MEMBERSHIP)}))
    @DeleteMapping("/{userId}")
    public ResponseEntity<ApiResponse<Void>> remove(@PathVariable Long userId) {
        memberAdminService.remove(userId);
        return ResponseEntity.noContent().build();
    }
}
