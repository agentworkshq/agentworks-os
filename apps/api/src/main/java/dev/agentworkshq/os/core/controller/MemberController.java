package dev.agentworkshq.os.core.controller;

import dev.agentworkshq.os.core.dto.MemberResponse;
import dev.agentworkshq.os.core.service.MemberService;
import dev.agentworkshq.os.shared.dto.ApiResponse;
import dev.agentworkshq.os.shared.dto.PageMetadata;
import dev.agentworkshq.os.shared.paging.Paging;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// The documentation annotation for responses is written out in full: the envelope has the same name.
@RestController
@RequestMapping("/api/members")
public class MemberController {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    @Operation(summary = "List the active members of the organization")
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
}
