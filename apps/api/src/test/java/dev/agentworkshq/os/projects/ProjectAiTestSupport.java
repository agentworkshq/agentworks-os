package dev.agentworkshq.os.projects;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.ApiTestSupport;
import dev.agentworkshq.os.ai.FakeGroq;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

/** Helpers for the tests of the AI features of goals and tasks, which talk to a local fake provider. */
abstract class ProjectAiTestSupport extends ApiTestSupport {

    static final String SUGGESTIONS_ANSWER = """
            {"suggestions": [
              {"title": "Write the welcome email", "description": "Explain the first steps.", "priority": "MEDIUM"},
              {"title": "Add a setup checklist", "description": "", "priority": "HIGH"}]}""";
    static final String SUMMARY_ANSWER = """
            {"summary": "The page is built.", "openQuestions": ["Who reviews it?"], "nextSteps": ["Review it"]}""";

    /** Fits both features: each reads its own fields and ignores the others. */
    static final String DEFAULT_ANSWER = """
            {"suggestions": [{"title": "Plan the release", "description": "", "priority": "LOW"}],
             "summary": "A summary.", "openQuestions": [], "nextSteps": []}""";

    protected final FakeGroq fake = FakeGroq.get();

    @DynamicPropertySource
    static void provider(DynamicPropertyRegistry registry) {
        registry.add("app.ai.groq.base-url", () -> FakeGroq.get().baseUrl());
    }

    @BeforeEach
    void resetProvider() {
        fake.reset();
        fake.answer(DEFAULT_ANSWER);
    }

    long createProduct(MockHttpSession session, String name) throws Exception {
        return createdId(send(session, post("/api/products"), body("name", name)));
    }

    long createGoal(MockHttpSession session, long productId, String title, String description) throws Exception {
        return createdId(send(session, post("/api/products/{id}/goals", productId),
                body("title", title, "description", description)));
    }

    long createTask(MockHttpSession session, long productId, String title, String description, Long goalId)
            throws Exception {
        return createdId(send(session, post("/api/products/{id}/tasks", productId),
                body("title", title, "description", description, "goalId", goalId)));
    }

    void comment(MockHttpSession session, long taskId, String text) throws Exception {
        send(session, post("/api/tasks/{id}/comments", taskId), body("body", text)).andExpect(status().isCreated());
    }

    ResultActions suggest(MockHttpSession session, long goalId, String json) throws Exception {
        return send(session, post("/api/goals/{id}/ai/task-suggestions", goalId), json);
    }

    ResultActions summarize(MockHttpSession session, long taskId) throws Exception {
        return send(session, post("/api/tasks/{id}/ai/summary", taskId), null);
    }

    JsonNode json(ResultActions result) throws Exception {
        return jsonMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    /** The system text of the n-th request the provider received. */
    String systemText(int n) throws Exception {
        return jsonMapper.readTree(fake.received().get(n).body()).path("messages").path(0).path("content").asString();
    }

    /** The user text of the n-th request the provider received. */
    String userText(int n) throws Exception {
        return jsonMapper.readTree(fake.received().get(n).body()).path("messages").path(1).path("content").asString();
    }

    /** Everything stored by the tables the AI endpoints must leave alone. */
    List<String> storedWork() {
        List<String> rows = new ArrayList<>();
        for (String table : List.of("products", "goals", "tasks", "task_comments", "teams", "team_members",
                "org_members", "users", "organizations")) {
            rows.addAll(jdbc.queryForList("SELECT CAST(t AS TEXT) FROM " + table + " t ORDER BY id", String.class));
        }
        return rows;
    }

    private long createdId(ResultActions result) throws Exception {
        return json(result.andExpect(status().isCreated())).path("data").path("id").asLong();
    }
}
