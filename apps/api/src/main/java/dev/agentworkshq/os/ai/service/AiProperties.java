package dev.agentworkshq.os.ai.service;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Settings of the AI features. AI is on only when both the key and the model are set.
 *
 * @param timeoutSeconds    how long a call to the provider may take, after a connection of at most 5 seconds
 * @param maxInputChars     the most characters of user text sent to the provider; longer text is cut
 * @param maxOutputTokens   the most tokens an answer may have
 * @param dailyLimitPerOrg  calls per organization and UTC day, counted in memory, so a restart starts at zero
 * @param allowInsecureProviderUrl  lets the provider address use plain http, for a local fake server only;
 *                          production refuses to start with it
 */
@Validated
@ConfigurationProperties("app.ai")
record AiProperties(@NotNull @Valid Groq groq, @Min(1) int timeoutSeconds, @Min(1) int maxInputChars,
                    @Min(1) int maxOutputTokens, @Min(1) int dailyLimitPerOrg,
                    boolean allowInsecureProviderUrl) {

    static final String DEFAULT_BASE_URL = "https://api.groq.com/openai/v1";

    /**
     * @param apiKey  the secret; it is never printed
     * @param model   the model name, chosen by the operator. There is no default
     * @param baseUrl address of the OpenAI-compatible API, without a trailing slash
     */
    record Groq(String apiKey, String model, String baseUrl) {

        Groq {
            apiKey = apiKey == null ? "" : apiKey.strip();
            model = model == null ? "" : model.strip();
            baseUrl = baseUrl == null || baseUrl.isBlank() ? DEFAULT_BASE_URL : baseUrl.strip().replaceAll("/+$", "");
        }

        /** The key is replaced by a mark, so that logging the settings cannot leak it. */
        @Override
        public String toString() {
            return "Groq[apiKey=" + (apiKey.isEmpty() ? "not set" : "****") + ", model=" + model
                    + ", baseUrl=hidden]";
        }
    }

    /**
     * The problems with the provider address, worded without the address itself: its user info and query
     * can hold secrets, so nothing of it is ever printed except the scheme and host (see {@link #endpoint()}).
     */
    java.util.List<String> baseUrlProblems() {
        java.net.URI uri;
        try {
            uri = new java.net.URI(groq.baseUrl());
        } catch (java.net.URISyntaxException e) {
            return java.util.List.of("GROQ_BASE_URL is not a valid address.");
        }
        java.util.List<String> problems = new java.util.ArrayList<>();
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            problems.add("GROQ_BASE_URL has no host.");
        }
        if (uri.getRawUserInfo() != null) {
            problems.add("GROQ_BASE_URL must not contain a user name or password.");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(java.util.Locale.ROOT);
        if (!scheme.equals("https") && !(scheme.equals("http") && allowInsecureProviderUrl)) {
            problems.add("GROQ_BASE_URL must start with https://. Plain http would send the key unprotected.");
        }
        return problems;
    }

    /** Scheme and host of the provider address, for logging; never the path, query or user info. */
    String endpoint() {
        try {
            java.net.URI uri = new java.net.URI(groq.baseUrl());
            return uri.getScheme() + "://" + uri.getHost();
        } catch (java.net.URISyntaxException e) {
            return "invalid address";
        }
    }

    boolean enabled() {
        return !groq.apiKey().isEmpty() && !groq.model().isEmpty();
    }
}
