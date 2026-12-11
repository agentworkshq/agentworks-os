package dev.agentworkshq.os.ai.dto;

import java.util.List;
import java.util.regex.Pattern;

/**
 * What another module asks of the AI.
 *
 * @param feature      short name of the feature, such as {@code task-summary}; it is the only thing written to
 *                     the log and the activity entry, so it must never hold user data
 * @param instructions what the model should do, written by the calling module and not by a user
 * @param data         the texts to work on, which the gateway wraps as data
 * @param jsonOutput   asks for JSON and checks that the answer is JSON. Features that show suggestions to a
 *                     person should always ask for it
 */
public record AiGatewayRequest(String feature, String instructions, List<AiDataBlock> data, boolean jsonOutput) {

    private static final Pattern FEATURE = Pattern.compile("[a-z][a-z0-9_-]{0,39}");

    public AiGatewayRequest {
        if (feature == null || !FEATURE.matcher(feature).matches()) {
            throw new IllegalArgumentException("The feature name must be 1 to 40 lower case letters, digits or hyphens");
        }
        if (instructions == null || instructions.isBlank()) {
            throw new IllegalArgumentException("The instructions must not be empty");
        }
        data = data == null ? List.of() : List.copyOf(data);
    }
}
