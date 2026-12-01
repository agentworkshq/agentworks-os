package dev.agentworkshq.os.core.controller;

import dev.agentworkshq.os.core.dto.ActivityLogResponse;
import dev.agentworkshq.os.core.service.ActivityQueryService;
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
@RequestMapping("/api/activity")
public class ActivityController {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final ActivityQueryService activityQueryService;

    public ActivityController(ActivityQueryService activityQueryService) {
        this.activityQueryService = activityQueryService;
    }

    @Operation(summary = "List what happened in the organization, newest first (administrators)")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Activity",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ActivityApiExamples.LIST)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid page parameters",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ActivityApiExamples.INVALID_PAGE)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ActivityApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not an administrator, or not an active member of an organization",
            content = @Content(mediaType = JSON, examples = {
                    @ExampleObject(name = "notAdministrator", value = ActivityApiExamples.FORBIDDEN),
                    @ExampleObject(name = "noOrganization", value = ActivityApiExamples.NO_ORGANIZATION)}))
    @GetMapping
    public ResponseEntity<ApiResponse<List<ActivityLogResponse>>> list(
            @RequestParam(defaultValue = Paging.DEFAULT_PAGE)
            @Min(value = 0, message = "E018") @Max(value = Paging.MAX_PAGE, message = "E018") int page,
            @RequestParam(defaultValue = Paging.DEFAULT_SIZE)
            @Min(value = 1, message = "E019") @Max(value = Paging.MAX_SIZE, message = "E019") int size) {
        Page<ActivityLogResponse> result = activityQueryService.list(PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.success("Activity retrieved successfully",
                result.getContent(), PageMetadata.from(result)));
    }
}
