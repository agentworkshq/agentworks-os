package dev.agentworkshq.os.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Only the gateway of the ai module may use the provider, which is how the limits, the audit entry and the
 * protection of the input apply to every call. The scan covers all source folders of the application.
 */
class AiProviderAccessTest {

    private static final Path MAIN = Path.of("src/main/java");
    private static final Path TEST = Path.of("src/test/java");
    private static final String AI_PACKAGE = "dev/agentworkshq/os/ai/";
    private static final Pattern PROVIDER_IMPORT = Pattern.compile(
            "import\\s+(static\\s+)?dev\\.agentworkshq\\.os\\.ai\\.service\\.(AiProvider|GroqProvider)\\b");
    private static final Pattern PROJECTS_IMPORT = Pattern.compile("dev\\.agentworkshq\\.os\\.projects\\.");

    @Test
    void noClassOutsideTheAiModuleImportsTheProviderOrItsGroqImplementation() throws IOException {
        List<String> found = new ArrayList<>();
        for (Path root : List.of(MAIN, TEST)) {
            for (Path file : javaFiles(root)) {
                String relative = root.relativize(file).toString().replace('\\', '/');
                if (!relative.startsWith(AI_PACKAGE) && PROVIDER_IMPORT.matcher(Files.readString(file)).find()) {
                    found.add(relative);
                }
            }
        }

        assertThat(found).as("classes outside the ai module that import the provider").isEmpty();
    }

    @Test
    void theProviderTypesAreNotPublic() throws IOException {
        for (String name : List.of("AiProvider", "GroqProvider")) {
            String source = Files.readString(MAIN.resolve(AI_PACKAGE + "service/" + name + ".java"));
            assertThat(source).as(name).doesNotContain("public interface " + name)
                    .doesNotContain("public final class " + name).doesNotContain("public class " + name);
        }
    }

    @Test
    void theAiModuleDoesNotImportTheProjectsModule() throws IOException {
        List<String> found = new ArrayList<>();
        for (Path file : javaFiles(MAIN.resolve(AI_PACKAGE))) {
            if (PROJECTS_IMPORT.matcher(Files.readString(file)).find()) {
                found.add(file.getFileName().toString());
            }
        }

        assertThat(found).as("ai classes that refer to the projects module").isEmpty();
    }

    private static List<Path> javaFiles(Path root) throws IOException {
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(path -> path.toString().endsWith(".java")).toList();
        }
    }
}
