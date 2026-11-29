package dev.agentworkshq.os.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.TestcontainersConfiguration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

// The complete application with the security filter chain in place.
@SpringBootTest(properties = "management.health.mail.enabled=false")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class AuthApiTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JsonMapper jsonMapper;

    @BeforeEach
    void emptyDatabase() {
        jdbc.execute("TRUNCATE activity_log, org_members, organizations, users RESTART IDENTITY CASCADE");
    }

    @Test
    void signupCreatesUserOrganizationAdminMembershipAndLogEntry() throws Exception {
        ResultActions result = signUp("Jane Doe", "Jane@Example.com", PASSWORD, "Acme Labs");

        result.andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/auth/me"))
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data.user.name").value("Jane Doe"))
                .andExpect(jsonPath("$.data.user.email").value("jane@example.com"))
                .andExpect(jsonPath("$.data.organization.name").value("Acme Labs"))
                .andExpect(jsonPath("$.data.organization.slug").value("acme-labs"))
                .andExpect(jsonPath("$.data.role").value("ADMIN"));
        assertNothingInternal(result);

        Map<String, Object> user = jdbc.queryForMap("SELECT * FROM users");
        assertThat(user)
                .containsEntry("email", "jane@example.com")
                .containsEntry("email_verified", true)
                .containsEntry("is_active", true)
                .containsEntry("is_deleted", false);
        assertThat((String) user.get("password_hash")).startsWith("$2").doesNotContain(PASSWORD);

        Map<String, Object> organization = jdbc.queryForMap("SELECT * FROM organizations");
        assertThat(organization).containsEntry("owner_id", user.get("id"));
        assertThat(jdbc.queryForMap("SELECT * FROM org_members"))
                .containsEntry("user_id", user.get("id"))
                .containsEntry("org_id", organization.get("id"))
                .containsEntry("role", "ADMIN");
        assertThat(jdbc.queryForMap("SELECT * FROM activity_log"))
                .containsEntry("user_id", user.get("id"))
                .containsEntry("org_id", organization.get("id"))
                .containsEntry("action", "SIGNUP")
                .containsEntry("detail", null);
    }

    @Test
    void duplicateEmailIsAConflictAndCreatesNothing() throws Exception {
        signUp("Jane Doe", "jane@example.com", PASSWORD, "Acme").andExpect(status().isCreated());

        ResultActions result = signUp("Other", "JANE@example.com", PASSWORD, "Other Org");

        assertError(result, 409, "E011", "/api/auth/signup");
        assertNothingInternal(result);
        assertThat(count("users")).isOne();
        assertThat(count("organizations")).isOne();
        assertThat(count("org_members")).isOne();
    }

    @Test
    void emailOfASoftDeletedUserStaysTaken() throws Exception {
        signUp("Jane Doe", "jane@example.com", PASSWORD, "Acme").andExpect(status().isCreated());
        jdbc.update("UPDATE users SET is_deleted = TRUE");

        assertError(signUp("Jane", "jane@example.com", PASSWORD, "Acme"), 409, "E011", "/api/auth/signup");
    }

    @Test
    void takenSlugGetsARandomSuffix() throws Exception {
        signUp("Jane", "jane@example.com", PASSWORD, "Acme").andExpect(status().isCreated());

        signUp("John", "john@example.com", PASSWORD, "ACME!").andExpect(status().isCreated());

        List<String> slugs = jdbc.queryForList("SELECT slug FROM organizations ORDER BY id", String.class);
        assertThat(slugs.get(0)).isEqualTo("acme");
        assertThat(slugs.get(1)).matches("acme-[a-z0-9]{6}");
    }

    @Test
    void invalidSignupListsTheFieldsAndCreatesNothing() throws Exception {
        ResultActions result = signUp("", "not-an-address", "short", "");

        assertError(result, 400, "E005", "/api/auth/signup")
                .andExpect(jsonPath("$.errors[*].field")
                        .value(containsInAnyOrder("name", "email", "password", "orgName")));
        assertThat(count("users")).isZero();
    }

    @Test
    void passwordLongerThanBcryptReadsIsRejected() throws Exception {
        // 37 characters, but 74 bytes.
        ResultActions result = signUp("Jane", "jane@example.com", "é".repeat(37), "Acme");

        assertError(result, 400, "E005", "/api/auth/signup")
                .andExpect(jsonPath("$.errors[0].field").value("password"));
    }

    @Test
    void loginThenMeReturnsTheProfile() throws Exception {
        signUp("Jane Doe", "jane@example.com", PASSWORD, "Acme").andExpect(status().isCreated());

        MockHttpSession session = new MockHttpSession();
        ResultActions login = logIn("JANE@example.com", PASSWORD, session);
        login.andExpect(status().isOk()).andExpect(jsonPath("$.data.role").value("ADMIN"));
        assertNothingInternal(login);

        ResultActions me = mockMvc.perform(get("/api/auth/me").session(session));

        me.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.id").value(1))
                .andExpect(jsonPath("$.data.user.name").value("Jane Doe"))
                .andExpect(jsonPath("$.data.user.email").value("jane@example.com"))
                .andExpect(jsonPath("$.data.organization.id").value(1))
                .andExpect(jsonPath("$.data.organization.name").value("Acme"))
                .andExpect(jsonPath("$.data.organization.slug").value("acme"))
                .andExpect(jsonPath("$.data.role").value("ADMIN"));
        assertNothingInternal(me);
        assertThat(actions()).containsExactly("SIGNUP", "LOGIN_SUCCESS");
    }

    @Test
    void meReadsTheCurrentRole() throws Exception {
        signUp("Jane", "jane@example.com", PASSWORD, "Acme").andExpect(status().isCreated());
        MockHttpSession session = new MockHttpSession();
        logIn("jane@example.com", PASSWORD, session).andExpect(status().isOk());
        jdbc.update("UPDATE org_members SET role = 'MEMBER'");

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(jsonPath("$.data.role").value("MEMBER"));
    }

    @Test
    void wrongPasswordIsRefusedAndLogged() throws Exception {
        signUp("Jane", "jane@example.com", PASSWORD, "Acme").andExpect(status().isCreated());
        MockHttpSession session = new MockHttpSession();

        ResultActions result = logIn("jane@example.com", "wrong-password", session);

        assertError(result, 401, "E010", "/api/auth/login");
        assertNothingInternal(result);
        assertThat(actions()).containsExactly("SIGNUP", "LOGIN_FAILED");
        mockMvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownEmailGetsTheSameAnswerAndNoLogEntry() throws Exception {
        ResultActions result = logIn("nobody@example.com", PASSWORD, new MockHttpSession());

        assertError(result, 401, "E010", "/api/auth/login")
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
        assertThat(count("activity_log")).isZero();
    }

    @Test
    void deactivatedUserCannotLogIn() throws Exception {
        signUp("Jane", "jane@example.com", PASSWORD, "Acme").andExpect(status().isCreated());
        jdbc.update("UPDATE users SET is_active = FALSE");

        ResultActions result = logIn("jane@example.com", PASSWORD, new MockHttpSession());

        assertError(result, 401, "E010", "/api/auth/login");
        assertThat(actions()).containsExactly("SIGNUP", "LOGIN_FAILED");
    }

    @Test
    void deactivatingAUserEndsAccessToTheProfile() throws Exception {
        signUp("Jane", "jane@example.com", PASSWORD, "Acme").andExpect(status().isCreated());
        MockHttpSession session = new MockHttpSession();
        logIn("jane@example.com", PASSWORD, session).andExpect(status().isOk());
        jdbc.update("UPDATE users SET is_active = FALSE");

        assertError(mockMvc.perform(get("/api/auth/me").session(session)), 401, "E003", "/api/auth/me");
    }

    @Test
    void meWithoutLoginIs401InTheEnvelope() throws Exception {
        ResultActions result = mockMvc.perform(get("/api/auth/me"));

        assertError(result, 401, "E003", "/api/auth/me")
                .andExpect(header().doesNotExist(HttpHeaders.LOCATION));
        assertNothingInternal(result);
    }

    @Test
    void missingCsrfTokenIs403InTheEnvelope() throws Exception {
        ResultActions result = mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(signupBody("Jane", "jane@example.com", PASSWORD, "Acme")));

        assertError(result, 403, "E004", "/api/auth/signup")
                .andExpect(header().doesNotExist(HttpHeaders.LOCATION));
        assertNothingInternal(result);
        assertThat(count("users")).isZero();
    }

    @Test
    void logoutEndsTheSessionAndIsLogged() throws Exception {
        signUp("Jane", "jane@example.com", PASSWORD, "Acme").andExpect(status().isCreated());
        MockHttpSession session = new MockHttpSession();
        logIn("jane@example.com", PASSWORD, session).andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/logout").session(session).with(csrf()))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        assertThat(session.isInvalid()).isTrue();
        assertThat(actions()).containsExactly("SIGNUP", "LOGIN_SUCCESS", "LOGOUT");
    }

    @Test
    void logoutWithoutLoginIs401() throws Exception {
        assertError(mockMvc.perform(post("/api/auth/logout").with(csrf())), 401, "E003", "/api/auth/logout");
    }

    @Test
    void otherApiPathsNeedALogin() throws Exception {
        assertError(mockMvc.perform(get("/api/anything")), 401, "E003", "/api/anything");
    }

    @Test
    void apiDocumentationIsPublicAndHasExamples() throws Exception {
        mockMvc.perform(get("/api/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/auth/signup'].post.responses['201']"
                        + ".content['application/json'].examples").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/auth/me'].get.responses['401']"
                        + ".content['application/json'].examples").isNotEmpty());
        mockMvc.perform(get("/api/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void passwordsNeverReachTheLogs(CapturedOutput output) throws Exception {
        signUp("Jane", "jane@example.com", PASSWORD, "Acme").andExpect(status().isCreated());
        signUp("Jane", "jane@example.com", PASSWORD, "Acme").andExpect(status().isConflict());
        logIn("jane@example.com", "wrong-password", new MockHttpSession()).andExpect(status().isUnauthorized());

        assertThat(output).doesNotContain(PASSWORD, "wrong-password");
    }

    private ResultActions signUp(String name, String email, String password, String orgName) throws Exception {
        return mockMvc.perform(post("/api/auth/signup")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(signupBody(name, email, password, orgName)));
    }

    private String signupBody(String name, String email, String password, String orgName) {
        return jsonMapper.writeValueAsString(
                Map.of("name", name, "email", email, "password", password, "orgName", orgName));
    }

    private ResultActions logIn(String email, String password, MockHttpSession session) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .with(csrf())
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of("email", email, "password", password))));
    }

    private static ResultActions assertError(ResultActions result, int httpStatus, String code, String path)
            throws Exception {
        return result.andExpect(status().is(httpStatus))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.errorCode").value(code))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    private static void assertNothingInternal(ResultActions result) throws Exception {
        assertThat(result.andReturn().getResponse().getContentAsString())
                .isNotEmpty()
                .doesNotContain("passwordHash", "password_hash", "$2a$", "\"active\"", "\"deleted\"", PASSWORD);
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private List<String> actions() {
        return jdbc.queryForList("SELECT action FROM activity_log ORDER BY id", String.class);
    }
}
