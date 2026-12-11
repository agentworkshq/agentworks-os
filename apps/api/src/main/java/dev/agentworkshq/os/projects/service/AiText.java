package dev.agentworkshq.os.projects.service;

import java.util.regex.Pattern;

/** Text handling around AI calls: cutting what is sent and cleaning what comes back. */
final class AiText {

    private static final Pattern MARKUP = Pattern.compile("<[^<>]*>");
    private static final Pattern LINE_BREAKS = Pattern.compile("\\r\\n?");
    private static final Pattern BLANK_RUNS = Pattern.compile("\\n{3,}");
    private static final Pattern WHITESPACE_RUN = Pattern.compile("\\s+");
    // Control characters and invisible formatting characters, such as the ones that turn text around.
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cc}\\p{Cf}&&[^\\n]]");

    private AiText() {
    }

    /** A short text on one line: no markup, no control characters, one space between words, cut to the limit. */
    static String line(String text, int maxLength) {
        String clean = withoutMarkup(LINE_BREAKS.matcher(text == null ? "" : text).replaceAll("\n"));
        clean = WHITESPACE_RUN.matcher(CONTROL.matcher(clean.replace('\n', ' ').replace('\t', ' ')).replaceAll(""))
                .replaceAll(" ");
        return capped(clean.strip(), maxLength);
    }

    /** Like {@link #line} but keeps line breaks, with at most one empty line in a row. */
    static String block(String text, int maxLength) {
        String clean = withoutMarkup(LINE_BREAKS.matcher(text == null ? "" : text).replaceAll("\n"));
        clean = CONTROL.matcher(clean.replace('\t', ' ')).replaceAll("");
        clean = BLANK_RUNS.matcher(clean).replaceAll("\n\n");
        return capped(clean.strip(), maxLength);
    }

    /** Cuts text that is too long at the last space that fits, or at the limit when there is none. */
    static String cut(String text, int maxLength) {
        if (text.length() <= maxLength) {
            return text;
        }
        int end = maxLength;
        if (end > 0 && Character.isHighSurrogate(text.charAt(end - 1))) {
            end--;
        }
        int space = lastWhitespace(text, end);
        return text.substring(0, space > end / 2 ? space : end).stripTrailing();
    }

    private static String withoutMarkup(String text) {
        String previous;
        String current = text;
        do {
            previous = current;
            current = MARKUP.matcher(previous).replaceAll("");
        } while (!current.equals(previous));
        return current.replace("<", "").replace(">", "");
    }

    private static String capped(String text, int maxLength) {
        if (text.codePointCount(0, text.length()) <= maxLength) {
            return text;
        }
        return text.substring(0, text.offsetByCodePoints(0, maxLength)).stripTrailing();
    }

    private static int lastWhitespace(String text, int end) {
        for (int i = Math.min(end, text.length() - 1); i > 0; i--) {
            if (Character.isWhitespace(text.charAt(i))) {
                return i;
            }
        }
        return -1;
    }
}
