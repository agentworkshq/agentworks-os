package dev.agentworkshq.os.core.controller;

import dev.agentworkshq.os.core.RateLimit;
import dev.agentworkshq.os.core.RateLimited;
import dev.agentworkshq.os.core.SessionManager;
import dev.agentworkshq.os.core.dto.AcceptInviteRequest;
import dev.agentworkshq.os.core.dto.CreateInviteRequest;
import dev.agentworkshq.os.core.dto.InviteDeliveryMetadata;
import dev.agentworkshq.os.core.dto.InviteInfoResponse;
import dev.agentworkshq.os.core.dto.InviteResponse;
import dev.agentworkshq.os.core.dto.MeResponse;
import dev.agentworkshq.os.core.service.AuthenticatedUser;
import dev.agentworkshq.os.core.service.InviteAcceptanceService;
import dev.agentworkshq.os.core.service.InviteService;
import dev.agentworkshq.os.shared.dto.ApiResponse;
import dev.agentworkshq.os.shared.dto.PageMetadata;
import dev.agentworkshq.os.shared.paging.Paging;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
@RequestMapping("/api/invites")
public class InviteController {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdOn"), Sort.Order.desc("id"));

    private final InviteService inviteService;
    private final InviteAcceptanceService acceptanceService;
    private final SessionManager sessionManager;

    public InviteController(InviteService inviteService, InviteAcceptanceService acceptanceService,
                            SessionManager sessionManager) {
        this.inviteService = inviteService;
        this.acceptanceService = acceptanceService;
        this.sessionManager = sessionManager;
    }

    @Operation(summary = "Invite someone to the organization by email (administrators)")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201",
            description = "Invite saved. The metadata tells whether the mail was sent",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.CREATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.CREATE_INVALID)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not an administrator, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Team not found",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.TEAM_NOT_FOUND)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409",
            description = "Already a member, or already invited",
            content = @Content(mediaType = JSON, examples = {
                    @ExampleObject(name = "alreadyMember", value = InviteApiExamples.ALREADY_MEMBER),
                    @ExampleObject(name = "alreadyInvited", value = InviteApiExamples.ALREADY_INVITED)}))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429", description = "Too many requests",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.CREATE_LIMITED)))
    @RateLimited(RateLimit.INVITE_CREATE)
    @PostMapping
    public ResponseEntity<ApiResponse<InviteResponse>> create(@Valid @RequestBody CreateInviteRequest request) {
        InviteService.Delivery delivery = inviteService.create(request);
        return ResponseEntity.created(URI.create("/api/invites/" + delivery.invite().id()))
                .body(ApiResponse.success("Invite created successfully", delivery.invite(),
                        new InviteDeliveryMetadata(delivery.emailSent())));
    }

    @Operation(summary = "List the invites of the organization, newest first (administrators)")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Invites",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.LIST)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid page parameters",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.INVALID_PAGE)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Not an administrator",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.FORBIDDEN)))
    @GetMapping
    public ResponseEntity<ApiResponse<List<InviteResponse>>> list(
            @RequestParam(defaultValue = Paging.DEFAULT_PAGE)
            @Min(value = 0, message = "E018") @Max(value = Paging.MAX_PAGE, message = "E018") int page,
            @RequestParam(defaultValue = Paging.DEFAULT_SIZE)
            @Min(value = 1, message = "E019") @Max(value = Paging.MAX_SIZE, message = "E019") int size) {
        Page<InviteResponse> result = inviteService.list(PageRequest.of(page, size, NEWEST_FIRST));
        return ResponseEntity.ok(ApiResponse.success("Invites retrieved successfully",
                result.getContent(), PageMetadata.from(result)));
    }

    @Operation(summary = "Send an invite again with a new link (administrators)")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
            description = "New link issued. The metadata tells whether the mail was sent",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.RESENT)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not an administrator, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Invite not found",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.NOT_FOUND)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409",
            description = "Accepted or revoked, or the address no longer needs this invite",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.CANNOT_RESEND)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429", description = "Too many requests",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.RESEND_LIMITED)))
    @RateLimited(RateLimit.INVITE_RESEND)
    @PostMapping("/{id}/resend")
    public ResponseEntity<ApiResponse<InviteResponse>> resend(@PathVariable Long id) {
        InviteService.Delivery delivery = inviteService.resend(id);
        return ResponseEntity.ok(ApiResponse.success("Invite sent again successfully", delivery.invite(),
                new InviteDeliveryMetadata(delivery.emailSent())));
    }

    @Operation(summary = "Revoke a pending invite (administrators)")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Revoked",
            content = @Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not an administrator, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Invite not found",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.NOT_FOUND)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Not pending",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.CANNOT_REVOKE)))
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> revoke(@PathVariable Long id) {
        inviteService.revoke(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Look up the invite behind a link (public)")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Pending invite",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.INFO)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.TOKEN_MISSING)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "Unknown, expired, revoked or used link",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.INFO_UNUSABLE)))
    @GetMapping("/info")
    public ResponseEntity<ApiResponse<InviteInfoResponse>> info(@RequestParam String token) {
        // The address of this request contains the token, so the answer must not be cached.
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Invite retrieved successfully", acceptanceService.info(token)));
    }

    @Operation(summary = "Accept an invite (public). A new account is logged in straight away")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Joined",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.ACCEPTED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
            description = "Invalid input, or name and password missing for a new account",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.ACCOUNT_DETAILS_MISSING)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not logged in with the invited address, or CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.WRONG_ACCOUNT)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "Unknown, expired, revoked or used link",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.ACCEPT_UNUSABLE)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Already a member",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.ACCEPT_ALREADY_MEMBER)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429", description = "Too many requests",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = InviteApiExamples.ACCEPT_LIMITED)))
    @RateLimited(RateLimit.INVITE_ACCEPT)
    @PostMapping("/accept")
    public ResponseEntity<ApiResponse<MeResponse>> accept(@Valid @RequestBody AcceptInviteRequest request,
                                                          @AuthenticationPrincipal AuthenticatedUser caller,
                                                          HttpServletRequest httpRequest,
                                                          HttpServletResponse httpResponse) {
        InviteAcceptanceService.Acceptance acceptance =
                acceptanceService.accept(request, caller == null ? null : caller.userId());
        if (acceptance.newSession() != null) {
            sessionManager.signIn(acceptance.newSession(), httpRequest, httpResponse);
        }
        return ResponseEntity.ok(ApiResponse.success("Invite accepted successfully", acceptance.profile()));
    }
}
