package dev.agentworkshq.os.ai.service;

import dev.agentworkshq.os.ai.dto.AiDataBlock;
import java.util.ArrayList;
import java.util.List;

/** Keeps the text sent to the provider within a maximum, cutting at whitespace. */
final class InputLimiter {

    /** The blocks that fit, and whether anything was cut or left out. */
    record Result(List<AiDataBlock> blocks, boolean truncated) {}

    private InputLimiter() {
    }

    /**
     * Counts the characters of all blocks together. The first block that does not fit is cut, and the blocks
     * after it are left out.
     */
    static Result limit(List<AiDataBlock> blocks, int maxChars) {
        List<AiDataBlock> kept = new ArrayList<>();
        int remaining = maxChars;
        boolean truncated = false;
        for (AiDataBlock block : blocks) {
            String text = block.text();
            if (truncated) {
                break;
            }
            if (text.length() <= remaining) {
                kept.add(block);
                remaining -= text.length();
            } else {
                truncated = true;
                String cut = cut(text, remaining);
                if (!cut.isEmpty()) {
                    kept.add(new AiDataBlock(block.label(), cut));
                }
            }
        }
        return new Result(kept, truncated);
    }

    /** The longest start of the text, up to the limit, that ends before whitespace. */
    static String cut(String text, int limit) {
        if (text.length() <= limit) {
            return text;
        }
        int end = limit;
        // A character outside the basic plane is two chars; never keep half of it.
        if (end > 0 && Character.isHighSurrogate(text.charAt(end - 1))) {
            end--;
        }
        int boundary = lastBoundary(text, end);
        return text.substring(0, boundary > 0 ? boundary : end).stripTrailing();
    }

    // The last whitespace at or before the end. The text continues after it, so a space at the end counts.
    private static int lastBoundary(String text, int end) {
        for (int i = Math.min(end, text.length() - 1); i > 0; i--) {
            if (Character.isWhitespace(text.charAt(i))) {
                return i;
            }
        }
        return -1;
    }
}
