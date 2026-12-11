package dev.agentworkshq.os.projects;

import static org.assertj.core.api.Assertions.assertThat;

import dev.agentworkshq.os.TestcontainersConfiguration;
import dev.agentworkshq.os.ai.FakeGroq;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;

// A key without a model: AI is off.
@SpringBootTest(properties = {"app.ai.groq.api-key=" + FakeGroq.KEY, "app.ai.groq.model="})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ProjectAiOffApiTest extends ProjectAiTestSupport {

    @Test
    void bothEndpointsAnswerThatAiIsNotConfiguredAndTheRestOfTheAppWorks() throws Exception {
        MockHttpSession admin = signUp("admin@example.com", "Acme");
        long product = createProduct(admin, "Mobile App");
        long goal = createGoal(admin, product, "Ship version 1", null);
        long task = createTask(admin, product, "Build the login page", "Needs a form", goal);
        int activityBefore = actions().size();

        assertError(suggest(admin, goal, null), 404, "E048", "/api/goals/" + goal + "/ai/task-suggestions");
        assertError(summarize(admin, task), 404, "E048", "/api/tasks/" + task + "/ai/summary");

        assertThat(fake.received()).isEmpty();
        assertThat(actions()).hasSize(activityBefore);
    }
}
