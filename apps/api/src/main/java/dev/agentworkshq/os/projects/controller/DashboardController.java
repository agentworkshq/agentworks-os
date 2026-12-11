package dev.agentworkshq.os.projects.controller;

import dev.agentworkshq.os.projects.dto.DashboardMetadata;
import dev.agentworkshq.os.projects.dto.DashboardSummaryResponse;
import dev.agentworkshq.os.projects.service.DashboardService;
import dev.agentworkshq.os.shared.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// The documentation annotation for responses is written out in full: the envelope has the same name.
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @Operation(summary = "Count the products, teams, members, invites, tasks and goals of the organization",
            description = "The goal counts cover at most the first 1000 active goals. When the organization has "
                    + "more, metadata.goalCountsTruncated is true.")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Summary",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.SUMMARY)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403",
            description = "Not an active member of an organization",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = ProjectApiExamples.NO_ORGANIZATION)))
    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<DashboardSummaryResponse>> summary() {
        DashboardService.Summary summary = dashboardService.summary();
        return ResponseEntity.ok(ApiResponse.success("Summary retrieved successfully", summary.counts(),
                new DashboardMetadata(summary.goalCountsTruncated())));
    }
}
