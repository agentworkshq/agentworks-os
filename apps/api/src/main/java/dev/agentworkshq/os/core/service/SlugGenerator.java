package dev.agentworkshq.os.core.service;

import dev.agentworkshq.os.core.repository.OrganizationRepository;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.ServiceException;
import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.Locale;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

/** Derives a unique, URL-safe slug from an organization name. */
@Component
class SlugGenerator {

    private static final int MAX_BASE_LENGTH = 50;
    private static final int SUFFIX_LENGTH = 6;
    private static final int MAX_ATTEMPTS = 5;
    private static final String SUFFIX_CHARACTERS = "abcdefghijklmnopqrstuvwxyz0123456789";
    private static final String FALLBACK = "org";

    private final OrganizationRepository organizationRepository;
    private final RandomGenerator random = new SecureRandom();

    SlugGenerator(OrganizationRepository organizationRepository) {
        this.organizationRepository = organizationRepository;
    }

    String uniqueSlug(String name) {
        String base = slugify(name);
        String candidate = base;
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            if (!organizationRepository.isSlugTaken(candidate)) {
                return candidate;
            }
            candidate = base + "-" + randomSuffix();
        }
        throw new ServiceException(ErrorMessages.E007);
    }

    static String slugify(String name) {
        // Decomposing first lets accented letters keep their base letter.
        String slug = Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
        if (slug.length() > MAX_BASE_LENGTH) {
            slug = slug.substring(0, MAX_BASE_LENGTH).replaceAll("-$", "");
        }
        return slug.isEmpty() ? FALLBACK : slug;
    }

    private String randomSuffix() {
        StringBuilder suffix = new StringBuilder(SUFFIX_LENGTH);
        for (int i = 0; i < SUFFIX_LENGTH; i++) {
            suffix.append(SUFFIX_CHARACTERS.charAt(random.nextInt(SUFFIX_CHARACTERS.length())));
        }
        return suffix.toString();
    }
}
