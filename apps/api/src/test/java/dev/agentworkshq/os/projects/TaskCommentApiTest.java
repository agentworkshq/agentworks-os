package dev.agentworkshq.os.projects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.TestcontainersConfiguration;
import jakarta.persistence.EntityManagerFactory;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.json.JsonMapper;

// The complete application with the security filter chain in place.
@SpringBootTest(properties = {"management.health.mail.enabled=false",
        "spring.jpa.properties.hibernate.generate_statistics=true"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TaskCommentApiTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private MockHttpSession admin;
    private MockHttpSession member;
    private MockHttpSession lead;
    private long adminId;
    private long memberId;
    private long product;
    private long task;

    @BeforeEach
    void freshOrganization() throws Exception {
        jdbc.execute("TRUNCATE task_comments, tasks, team_members, teams, products, activity_log, org_members, "
                + "organizations, users RESTART IDENTITY CASCADE");
        admin = signUp("admin@example.com", "Acme");
        adminId = userId("admin@example.com");
        memberId = addUser("mia@example.com", "Mia", "MEMBER", 1);
        addUser("lee@example.com", "Lee", "LEAD", 1);
        member = logIn("mia@example.com");
        lead = logIn("lee@example.com");
        product = createdId(send(admin, post("/api/products"), body("name", "Mobile App")));
        task = createdId(send(admin, post("/api/products/{id}/tasks", product), body("title", "Fix login")));
    }

    @Test
    void anyoneWhoSeesATaskCanCommentOnItEvenWithoutOwningIt() throws Exception {
        send(member, post("/api/tasks/{id}/comments", task), body("body", "  Looks good to me  "))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/comments/1"))
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.taskId").value(task))
                .andExpect(jsonPath("$.data.body").value("Looks good to me"))
                .andExpect(jsonPath("$.data.author.id").value(memberId))
                .andExpect(jsonPath("$.data.author.name").value("Mia"))
                .andExpect(jsonPath("$.data.author.active").value(true))
                .andExpect(jsonPath("$.data.createdOn").isNotEmpty())
                .andExpect(jsonPath("$.data.updatedOn").isNotEmpty())
                .andExpect(jsonPath("$.data.edited").value(false));

        send(lead, post("/api/tasks/{id}/comments", task), body("body", "Second")).andExpect(status().isCreated());
        assertThat(actions()).containsExactly("COMMENT_ADDED", "COMMENT_ADDED");
    }

    @Test
    void commentsAreListedOldestFirstInPages() throws Exception {
        for (int i = 1; i <= 5; i++) {
            comment(admin, task, "Comment " + i);
        }

        read(member, "/api/tasks/" + task + "/comments?page=0&size=2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].body").value(contains("Comment 1", "Comment 2")))
                .andExpect(jsonPath("$.metadata.currentPage").value(0))
                .andExpect(jsonPath("$.metadata.pageSize").value(2))
                .andExpect(jsonPath("$.metadata.totalPages").value(3))
                .andExpect(jsonPath("$.metadata.totalItems").value(5));
        read(member, "/api/tasks/" + task + "/comments?page=2&size=2")
                .andExpect(jsonPath("$.data[*].body").value(contains("Comment 5")));
        // The order cannot be changed by the caller.
        read(member, "/api/tasks/" + task + "/comments?sort=createdOn,desc&size=100")
                .andExpect(jsonPath("$.data[0].body").value("Comment 1"));
        assertError(read(member, "/api/tasks/" + task + "/comments?size=101"), 400, "E019",
                "/api/tasks/" + task + "/comments");
        read(member, "/api/tasks/" + task + "/comments?size=100").andExpect(status().isOk());
    }

    @Test
    void onlyTheAuthorEditsACommentAndNotEvenAnAdministrator() throws Exception {
        long id = comment(member, task, "First version");
        String path = "/api/comments/" + id;

        assertForbidden(send(admin, put(path), body("body", "Changed by admin")), path);
        assertForbidden(send(lead, put(path), body("body", "Changed by lead")), path);
        assertThat(bodyOf(id)).isEqualTo("First version");

        send(member, put(path), body("body", "Second version"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.body").value("Second version"))
                .andExpect(jsonPath("$.data.edited").value(true));
        assertThat(actions()).containsExactly("COMMENT_ADDED", "COMMENT_EDITED");
    }

    @Test
    void theAuthorOrAnAdministratorDeletesAComment() throws Exception {
        long mine = comment(member, task, "Mine");
        long leads = comment(lead, task, "From the lead");
        long adminsOwn = comment(admin, task, "From the admin");

        assertForbidden(send(member, delete("/api/comments/" + leads), null), "/api/comments/" + leads);
        assertForbidden(send(lead, delete("/api/comments/" + adminsOwn), null), "/api/comments/" + adminsOwn);
        assertThat(count("task_comments WHERE is_deleted = FALSE")).isEqualTo(3);

        send(member, delete("/api/comments/" + mine), null).andExpect(status().isNoContent())
                .andExpect(content().string(""));
        send(admin, delete("/api/comments/" + leads), null).andExpect(status().isNoContent());
        send(lead, delete("/api/comments/" + adminsOwn), null).andExpect(status().isForbidden());

        assertThat(jdbc.queryForObject("SELECT is_deleted FROM task_comments WHERE id = ?", Boolean.class, mine))
                .isTrue();
        read(admin, "/api/tasks/" + task + "/comments").andExpect(jsonPath("$.data[*].body")
                .value(contains("From the admin")));
        assertError(send(member, put("/api/comments/" + mine), body("body", "Again")), 404, "E041",
                "/api/comments/" + mine);
        assertThat(actions()).containsSubsequence("COMMENT_DELETED", "COMMENT_DELETED");
    }

    @Test
    void anotherOrganizationsTasksAndCommentsAreNotFound() throws Exception {
        long id = comment(admin, task, "Private");
        MockHttpSession outsider = signUp("outsider@example.com", "Other Org");

        assertError(send(outsider, post("/api/tasks/{id}/comments", task), body("body", "Hi")), 404, "E036",
                "/api/tasks/" + task + "/comments");
        assertError(read(outsider, "/api/tasks/" + task + "/comments"), 404, "E036",
                "/api/tasks/" + task + "/comments");
        assertError(send(outsider, put("/api/comments/" + id), body("body", "Hi")), 404, "E041",
                "/api/comments/" + id);
        assertError(send(outsider, delete("/api/comments/" + id), null), 404, "E041", "/api/comments/" + id);
        assertThat(count("task_comments")).isEqualTo(1);
        assertThat(count("task_comments WHERE is_deleted = TRUE")).isZero();
    }

    @Test
    void deletingATaskDeletesItsCommentsInTheSameTransaction() throws Exception {
        long other = createdId(send(admin, post("/api/products/{id}/tasks", product), body("title", "Other")));
        long first = comment(admin, task, "On the deleted task");
        long second = comment(member, other, "On the other task");

        send(admin, delete("/api/tasks/" + task), null).andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("SELECT is_deleted FROM task_comments WHERE id = ?", Boolean.class, first))
                .isTrue();
        assertThat(jdbc.queryForObject("SELECT is_deleted FROM task_comments WHERE id = ?", Boolean.class, second))
                .isFalse();
        assertError(read(admin, "/api/tasks/" + task + "/comments"), 404, "E036", "/api/tasks/" + task + "/comments");
        assertError(send(admin, delete("/api/comments/" + first), null), 404, "E041", "/api/comments/" + first);
        read(admin, "/api/tasks/" + other + "/comments").andExpect(jsonPath("$.metadata.totalItems").value(1));
    }

    @Test
    void deletingAProductDeletesTheCommentsOfItsTasks() throws Exception {
        comment(admin, task, "Gone with the product");

        send(admin, delete("/api/products/" + product), null).andExpect(status().isNoContent());

        assertThat(count("task_comments WHERE is_deleted = FALSE")).isZero();
    }

    @Test
    void theTextIsTrimmedAndMustHaveBetweenOneAndFourThousandCharacters() throws Exception {
        String path = "/api/tasks/" + task + "/comments";
        for (String bad : new String[] {"", "   ", " \n\t "}) {
            assertError(send(member, post(path), body("body", bad)), 400, "E005", path)
                    .andExpect(jsonPath("$.errors[0].field").value("body"));
        }
        assertError(send(member, post(path), body()), 400, "E005", path);
        assertError(send(member, post(path), body("body", "x".repeat(4001))), 400, "E005", path);

        send(member, post(path), body("body", "x".repeat(4000))).andExpect(status().isCreated());
        // The spaces around the text do not count towards the limit.
        send(member, post(path), body("body", "  " + "y".repeat(4000) + "  ")).andExpect(status().isCreated());
        assertThat(jdbc.queryForObject("SELECT MAX(CHAR_LENGTH(body)) FROM task_comments", Integer.class))
                .isEqualTo(4000);

        long id = comment(member, task, "Short");
        assertError(send(member, put("/api/comments/" + id), body("body", " ")), 400, "E005", "/api/comments/" + id);
        assertError(send(member, put("/api/comments/" + id), body("body", "x".repeat(4001))), 400, "E005",
                "/api/comments/" + id);
        assertThat(bodyOf(id)).isEqualTo("Short");
        // The table refuses what the API would have refused.
        assertThat(rejectedByTable("   ")).isTrue();
        assertThat(rejectedByTable("x".repeat(4001))).isTrue();
    }

    @Test
    void authorsOfAPageAreLookedUpInOneBatchWhateverTheirNumber() throws Exception {
        comment(admin, task, "one");
        comment(member, task, "two");
        int fewAuthors = queriesFor("/api/tasks/" + task + "/comments");

        for (int i = 0; i < 10; i++) {
            long author = addUser("extra" + i + "@example.com", "Extra " + i, "MEMBER", 1);
            jdbc.update("""
                    INSERT INTO task_comments (created_on, updated_on, is_active, is_deleted, task_id,
                                               author_user_id, body)
                    VALUES (now(), now(), TRUE, FALSE, ?, ?, 'more')""", task, author);
        }
        assertThat(queriesFor("/api/tasks/" + task + "/comments?size=100")).isEqualTo(fewAuthors);
        read(admin, "/api/tasks/" + task + "/comments?size=100")
                .andExpect(jsonPath("$.metadata.totalItems").value(12))
                .andExpect(jsonPath("$.data[11].author.name").value("Extra 9"));
    }

    @Test
    void authorsWhoLeftTheOrganizationOrWereDeactivatedAreMarked() throws Exception {
        long deactivated = addUser("gone@example.com", "Gone", "MEMBER", 1);
        long removed = addUser("removed@example.com", "Removed", "MEMBER", 1);
        for (long author : new long[] {deactivated, removed}) {
            jdbc.update("""
                    INSERT INTO task_comments (created_on, updated_on, is_active, is_deleted, task_id,
                                               author_user_id, body)
                    VALUES (now(), now(), TRUE, FALSE, ?, ?, 'old')""", task, author);
        }
        jdbc.update("UPDATE org_members SET is_active = FALSE WHERE user_id = ?", deactivated);
        jdbc.update("UPDATE org_members SET is_deleted = TRUE, is_active = FALSE WHERE user_id = ?", removed);

        read(admin, "/api/tasks/" + task + "/comments")
                .andExpect(jsonPath("$.data[0].author.name").value("Gone"))
                .andExpect(jsonPath("$.data[0].author.active").value(false))
                .andExpect(jsonPath("$.data[1].author.name").value(nullValue()))
                .andExpect(jsonPath("$.data[1].author.active").value(false));
    }

    @Test
    void theTextOfACommentNeverReachesTheActivityLog() throws Exception {
        String secret = "the-launch-code-is-4711";
        long id = comment(member, task, secret);
        send(member, put("/api/comments/" + id), body("body", secret + " edited")).andExpect(status().isOk());
        send(member, delete("/api/comments/" + id), null).andExpect(status().isNoContent());

        assertThat(jdbc.queryForList("SELECT action, detail FROM activity_log WHERE action LIKE 'COMMENT%' ORDER BY id"))
                .extracting(row -> row.get("action") + ": " + row.get("detail"))
                .containsExactly("COMMENT_ADDED: comment 1, task " + task,
                        "COMMENT_EDITED: comment 1, task " + task,
                        "COMMENT_DELETED: comment 1, task " + task);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM activity_log WHERE CAST(activity_log AS TEXT) LIKE ?",
                Integer.class, "%launch-code%")).isZero();
    }

    @Test
    void theEndpointsNeedALogin() throws Exception {
        mockMvc.perform(get("/api/tasks/{id}/comments", task)).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/tasks/{id}/comments", task).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body("body", "Hi"))).andExpect(status().isUnauthorized());
    }

    // ---- helpers ----

    private long comment(MockHttpSession session, long taskId, String text) throws Exception {
        return createdId(send(session, post("/api/tasks/{id}/comments", taskId), body("body", text)));
    }

    private String bodyOf(long id) {
        return jdbc.queryForObject("SELECT body FROM task_comments WHERE id = ?", String.class, id);
    }

    private boolean rejectedByTable(String text) {
        try {
            jdbc.update("""
                    INSERT INTO task_comments (created_on, updated_on, is_active, is_deleted, task_id,
                                               author_user_id, body)
                    VALUES (now(), now(), TRUE, FALSE, ?, ?, ?)""", task, adminId, text);
            return false;
        } catch (org.springframework.dao.DataIntegrityViolationException expected) {
            return true;
        }
    }

    private int queriesFor(String path) throws Exception {
        SessionFactory sessions = entityManagerFactory.unwrap(SessionFactory.class);
        sessions.getStatistics().clear();
        read(admin, path).andExpect(status().isOk());
        return (int) sessions.getStatistics().getPrepareStatementCount();
    }

    private List<String> actions() {
        return jdbc.queryForList("SELECT action FROM activity_log WHERE action LIKE 'COMMENT%' ORDER BY id",
                String.class);
    }

    private int count(String tableAndCondition) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tableAndCondition, Integer.class);
    }

    private MockHttpSession signUp(String email, String orgName) throws Exception {
        mockMvc.perform(post("/api/auth/signup").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("name", "Admin", "email", email, "password", PASSWORD, "orgName", orgName)))
                .andExpect(status().isCreated());
        return logIn(email);
    }

    private MockHttpSession logIn(String email) throws Exception {
        MockHttpSession session = new MockHttpSession();
        send(session, post("/api/auth/login"), body("email", email, "password", PASSWORD))
                .andExpect(status().isOk());
        return session;
    }

    /** There is no invitation here, so further people are written straight to the database. */
    private long addUser(String email, String name, String role, long orgId) {
        Long id = jdbc.queryForObject("""
                INSERT INTO users (created_on, updated_on, is_active, is_deleted, name, email, password_hash)
                SELECT now(), now(), TRUE, FALSE, ?, ?, password_hash FROM users ORDER BY id LIMIT 1
                RETURNING id""", Long.class, name, email);
        jdbc.update("""
                INSERT INTO org_members (created_on, updated_on, is_active, is_deleted, org_id, user_id, role)
                VALUES (now(), now(), TRUE, FALSE, ?, ?, ?)""", orgId, id, role);
        return id;
    }

    private long userId(String email) {
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    private long createdId(ResultActions result) throws Exception {
        String json = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return jsonMapper.readTree(json).path("data").path("id").asLong();
    }

    private ResultActions read(MockHttpSession session, String path) throws Exception {
        // The paths are written as they go over the wire, so they must not be encoded a second time.
        return mockMvc.perform(get(java.net.URI.create(path)).session(session));
    }

    private ResultActions send(MockHttpSession session, MockHttpServletRequestBuilder request, String json)
            throws Exception {
        request.session(session).with(csrf());
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mockMvc.perform(request);
    }

    /** A JSON object made of alternating names and values; a null value leaves the field out. */
    private String body(Object... namesAndValues) {
        Map<Object, Object> values = new LinkedHashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            if (namesAndValues[i + 1] != null) {
                values.put(namesAndValues[i], namesAndValues[i + 1]);
            }
        }
        return jsonMapper.writeValueAsString(values);
    }

    private static ResultActions assertError(ResultActions result, int httpStatus, String code, String path)
            throws Exception {
        return result.andExpect(status().is(httpStatus))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.errorCode").value(code))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.path").value(path));
    }

    private static void assertForbidden(ResultActions result, String path) throws Exception {
        assertError(result, 403, "E004", path).andExpect(jsonPath("$.message").value("Access denied"));
    }
}
