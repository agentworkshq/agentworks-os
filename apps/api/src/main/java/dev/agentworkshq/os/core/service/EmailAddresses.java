package dev.agentworkshq.os.core.service;

import java.util.Locale;

final class EmailAddresses {

    private EmailAddresses() {
    }

    /** The form in which addresses are stored and looked up. */
    static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
