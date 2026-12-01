package dev.agentworkshq.os;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.json.JsonMapper;

/**
 * Helpers for tests that run the whole application against a real database. People are created
 * through signup or written straight to the database, and invites are stored with a token the test
 * knows, so that no mail server is needed.
 */
public abstract class ApiTestSupport {

    protected static final String PASSWORD = "correct-horse-battery";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected JsonMapper jsonMapper;

    @BeforeEach
    void emptyDatabase() {
        jdbc.execute("TRUNCATE invites, team_members, teams, products, activity_log, org_members, organizations, "
                + "users RESTART IDENTITY CASCADE");
    }

    /** Creates an account with an organization it owns, and logs in. */
    protected MockHttpSession signUp(String email, String orgName) throws Exception {
        mockMvc.perform(post("/api/auth/signup").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("name", name(email), "email", email, "password", PASSWORD,
                                "orgName", orgName)))
                .andExpect(status().isCreated());
        return logIn(email);
    }

    protected MockHttpSession logIn(String email) throws Exception {
        MockHttpSession session = new MockHttpSession();
        send(session, post("/api/auth/login"), body("email", email, "password", PASSWORD))
                .andExpect(status().isOk());
        return session;
    }

    /** The part of the address before the @ sign, which is also the name the account is given. */
    protected static String name(String email) {
        return email.substring(0, email.indexOf('@'));
    }

    /** Adds an account with an active membership, written straight to the database. */
    protected long addUser(String email, String role, long orgId) {
        long id = addUserWithoutOrganization(email);
        jdbc.update("""
                INSERT INTO org_members (created_on, updated_on, is_active, is_deleted, org_id, user_id, role)
                VALUES (now(), now(), TRUE, FALSE, ?, ?, ?)""", orgId, id, role);
        return id;
    }

    protected long addUserWithoutOrganization(String email) {
        return jdbc.queryForObject("""
                INSERT INTO users (created_on, updated_on, is_active, is_deleted, name, email, password_hash)
                SELECT now(), now(), TRUE, FALSE, ?, ?, password_hash FROM users ORDER BY id LIMIT 1
                RETURNING id""", Long.class, name(email), email);
    }

    protected long userId(String email) {
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    protected long orgId(String name) {
        return jdbc.queryForObject("SELECT id FROM organizations WHERE name = ?", Long.class, name);
    }

    /** Stores an invite for the address and returns the token that opens it. */
    protected String insertInvite(long orgId, String email, String role, Long teamId, String status,
                                  String expiresIn) throws NoSuchAlgorithmException {
        String token = "token-" + email + "-" + System.nanoTime();
        String hash = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        long invitedBy = jdbc.queryForObject("SELECT user_id FROM org_members WHERE org_id = ? LIMIT 1",
                Long.class, orgId);
        jdbc.update("""
                INSERT INTO invites (created_on, updated_on, is_active, is_deleted, org_id, email, role, team_id,
                                     token_hash, status, invited_by, expires_at)
                VALUES (now(), now(), TRUE, FALSE, ?, ?, ?, ?, ?, ?, ?, now() + CAST(? AS INTERVAL))""",
                orgId, email, role, teamId, hash, status, invitedBy, expiresIn);
        return token;
    }

    protected String insertInvite(long orgId, String email, String role, Long teamId) throws Exception {
        return insertInvite(orgId, email, role, teamId, "PENDING", "7 days");
    }

    protected ResultActions accept(MockHttpSession session, String token) throws Exception {
        return send(session, post("/api/invites/accept"), body("token", token));
    }

    protected ResultActions read(MockHttpSession session, String path) throws Exception {
        return mockMvc.perform(get(path).session(session));
    }

    protected ResultActions send(MockHttpSession session, MockHttpServletRequestBuilder request, String json)
            throws Exception {
        request.session(session).with(csrf());
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mockMvc.perform(request);
    }

    /** A JSON object made of alternating names and values. A {@code null} value leaves the field out. */
    protected String body(Object... namesAndValues) {
        Map<Object, Object> values = new LinkedHashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            if (namesAndValues[i + 1] != null) {
                values.put(namesAndValues[i], namesAndValues[i + 1]);
            }
        }
        return jsonMapper.writeValueAsString(values);
    }

    protected static ResultActions assertError(ResultActions result, int httpStatus, String code, String path)
            throws Exception {
        return result.andExpect(status().is(httpStatus))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.errorCode").value(code))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    protected static void assertForbidden(ResultActions result, String path) throws Exception {
        assertError(result, 403, "E004", path).andExpect(jsonPath("$.message").value("Access denied"));
    }

    protected static void assertNoActiveOrganization(ResultActions result, String path) throws Exception {
        assertError(result, 403, "E029", path)
                .andExpect(jsonPath("$.message").value("You are not an active member of an organization"));
    }

    protected static void assertNothingInternal(ResultActions result) throws Exception {
        assertThat(result.andReturn().getResponse().getContentAsString())
                .isNotEmpty()
                .doesNotContain("\"deleted\"", "\"orgId\"", "passwordHash", "password_hash");
    }

    protected int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    /** The stored actions of the activity log, oldest first. */
    protected List<String> actions() {
        return jdbc.queryForList("SELECT action FROM activity_log ORDER BY id", String.class);
    }

    /** Everything stored by the tables that the tests change, to show that a refused request changed nothing. */
    protected List<String> snapshot() {
        List<String> rows = new ArrayList<>();
        for (String table : List.of("org_members", "team_members", "teams", "products", "invites", "activity_log")) {
            rows.addAll(jdbc.queryForList("SELECT CAST(t AS TEXT) FROM " + table + " t ORDER BY id", String.class));
        }
        return rows;
    }
}
