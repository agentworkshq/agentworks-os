package dev.agentworkshq.os.projects.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/** Both fields are optional. The count defaults to 5. The focus is plain text that names a topic. */
public record AiTaskSuggestionsRequest(
        @Size(max = 300) String focus,
        @Min(1) @Max(8) Integer count
) {}
