package dev.agentworkshq.os.projects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.TestcontainersConfiguration;
import dev.agentworkshq.os.ai.FakeGroq;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;

// One call per user and hour, and two per organization and day.
@SpringBootTest(properties = {
        "app.ai.groq.api-key=" + FakeGroq.KEY,
        "app.ai.groq.model=test-model",
        "app.rate-limit.window=1h",
        "app.rate-limit.ai=1",
        "app.ai.daily-limit-per-org=2"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ProjectAiLimitApiTest extends ProjectAiTestSupport {

    @Test
    void bothEndpointsShareTheLimitOfTheUserAndTheDailyLimitOfTheOrganization() throws Exception {
        MockHttpSession admin = signUp("admin@example.com", "Acme");
        addUser("lena@example.com", "LEAD", orgId("Acme"));
        addUser("mia@example.com", "LEAD", orgId("Acme"));
        addUser("noa@example.com", "LEAD", orgId("Acme"));
        MockHttpSession lena = logIn("lena@example.com");
        MockHttpSession mia = logIn("mia@example.com");
        MockHttpSession noa = logIn("noa@example.com");
        long product = createProduct(admin, "Mobile App");
        long goal = createGoal(admin, product, "Ship version 1", null);
        long task = createTask(admin, product, "Build the login page", "Needs a form", goal);
        fake.answer(SUGGESTIONS_ANSWER);

        // The first call of the admin uses its one call; a second one of either kind is refused.
        suggest(admin, goal, null).andExpect(status().isOk());
        assertError(summarize(admin, task), 429, "E054", "/api/tasks/" + task + "/ai/summary");
        assertError(suggest(admin, goal, null), 429, "E054", "/api/goals/" + goal + "/ai/task-suggestions");
        assertThat(fake.received()).hasSize(1);

        // Another user is not held back by it, and takes the second call of the organization.
        fake.answer(SUMMARY_ANSWER);
        summarize(lena, task).andExpect(status().isOk());

        // The organization is used up for the day, whoever asks and whatever the feature.
        assertError(summarize(mia, task), 429, "E055", "/api/tasks/" + task + "/ai/summary");
        assertError(suggest(noa, goal, null), 429, "E055", "/api/goals/" + goal + "/ai/task-suggestions");
        assertThat(fake.received()).hasSize(2);
        assertThat(actions().stream().filter("AI_USED"::equals).count()).isEqualTo(2);
    }
}
