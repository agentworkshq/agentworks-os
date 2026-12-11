package dev.agentworkshq.os.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The ai module may use the shared code and a few public parts of core, and nothing of the feature modules. */
class AiModuleDependencyTest {

    private static final Path SOURCES = Path.of("src/main/java/dev/agentworkshq/os/ai");
    private static final String BASE = "dev.agentworkshq.os.";

    private static final Set<String> ALLOWED_CORE = Set.of(
            "core.RateLimit", "core.RateLimiter",
            "core.service.CurrentUserContext", "core.service.ActivityLogger", "core.service.ActivityAction",
            "core.service.Role");

    @Test
    void theAiModuleDoesNotDependOnTheProjectsModuleOrOtherModules() throws IOException {
        List<String> found = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                for (String line : Files.readAllLines(file)) {
                    int at = line.indexOf(BASE);
                    while (at >= 0) {
                        String reference = line.substring(at + BASE.length()).split("[^A-Za-z0-9_.]", 2)[0];
                        if (!allowed(reference)) {
                            found.add(file.getFileName() + ": " + BASE + reference);
                        }
                        at = line.indexOf(BASE, at + 1);
                    }
                }
            }
        }

        assertThat(found).as("references that leave the ai module").isEmpty();
    }

    @Test
    void theProjectsModuleIsNotNamedAnywhereInTheAiModule() throws IOException {
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                assertThat(Files.readString(file)).as(file.toString()).doesNotContain(".projects.");
            }
        }
    }

    private static boolean allowed(String reference) {
        return reference.startsWith("ai.") || reference.equals("ai") || reference.startsWith("shared.")
                || ALLOWED_CORE.stream().anyMatch(reference::startsWith);
    }
}
