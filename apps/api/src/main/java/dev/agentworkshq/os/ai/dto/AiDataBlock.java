package dev.agentworkshq.os.ai.dto;

import java.util.regex.Pattern;

/**
 * A piece of text that a person asked the AI to work on. It reaches the model only as delimited data.
 *
 * @param label names the block for the model, lower case letters, digits, spaces and hyphens
 * @param text  the text; never part of the instructions
 */
public record AiDataBlock(String label, String text) {

    private static final Pattern LABEL = Pattern.compile("[a-z0-9][a-z0-9 -]{0,39}");

    public AiDataBlock {
        if (label == null || !LABEL.matcher(label).matches()) {
            throw new IllegalArgumentException("A data block needs a short label of letters, digits, spaces and hyphens");
        }
        text = text == null ? "" : text;
    }
}
