package dev.agentworkshq.os.core.service;

import java.util.regex.Pattern;

/** Makes text that users chose safe to put into a mail. */
final class MailText {

    private static final int MAX_LENGTH = 100;

    // Control characters, line and paragraph separators, and the marks that reorder text.
    private static final Pattern UNSAFE =
            Pattern.compile("[\\p{Cc}\\p{Zl}\\p{Zp}\\x{202A}-\\x{202E}\\x{2066}-\\x{2069}]+");

    private MailText() {
    }

    /** The text as one line of limited length. */
    static String singleLine(String text) {
        String line = UNSAFE.matcher(text).replaceAll(" ").strip();
        return line.codePointCount(0, line.length()) <= MAX_LENGTH
                ? line
                : line.substring(0, line.offsetByCodePoints(0, MAX_LENGTH));
    }
}
