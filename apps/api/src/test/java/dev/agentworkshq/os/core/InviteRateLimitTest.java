package dev.agentworkshq.os.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

// No mail server runs here: port 1 refuses connections, and invites are saved all the same.
@SpringBootTest(properties = {
        "management.health.mail.enabled=false",
        "spring.mail.host=127.0.0.1",
        "spring.mail.port=1",
        "app.rate-limit.window=1h",
        "app.rate-limit.invite-create=2",
        "app.rate-limit.invite-accept=2"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class InviteRateLimitTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void creatingInvitesBeyondTheLimitIs429ForThatAdministratorOnly() throws Exception {
        jdbc.execute("TRUNCATE invites, activity_log, org_members, organizations, users RESTART IDENTITY CASCADE");
        MockHttpSession first = signUpAndLogIn("first@example.com", "First");
        MockHttpSession second = signUpAndLogIn("second@example.com", "Second");

        for (String name : new String[] {"one", "two"}) {
            invite(first, name + "@example.com")
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.metadata.emailSent").value(false));
        }

        assertTooManyRequests(invite(first, "three@example.com"), "/api/invites");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM invites", Integer.class)).isEqualTo(2);
        invite(second, "three@example.com").andExpect(status().isCreated());
    }

    @Test
    void acceptAttemptsBeyondTheLimitAre429ForThatAddressOnly() throws Exception {
        accept("10.0.0.1").andExpect(status().isNotFound());
        accept("10.0.0.1").andExpect(status().isNotFound());

        assertTooManyRequests(accept("10.0.0.1"), "/api/invites/accept");

        accept("10.0.0.2").andExpect(status().isNotFound());
    }

    private MockHttpSession signUpAndLogIn(String email, String orgName) throws Exception {
        MockHttpSession session = new MockHttpSession();
        postJson(session, "/api/auth/signup", """
                {"name": "Admin", "email": "%s", "password": "correct-horse-battery", "orgName": "%s"}"""
                .formatted(email, orgName)).andExpect(status().isCreated());
        postJson(session, "/api/auth/login", """
                {"email": "%s", "password": "correct-horse-battery"}""".formatted(email))
                .andExpect(status().isOk());
        return session;
    }

    private ResultActions invite(MockHttpSession session, String email) throws Exception {
        return postJson(session, "/api/invites", """
                {"email": "%s", "role": "MEMBER"}""".formatted(email));
    }

    private ResultActions accept(String address) throws Exception {
        return mockMvc.perform(post("/api/invites/accept")
                .with(csrf())
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\": \"unknown\"}"));
    }

    private ResultActions postJson(MockHttpSession session, String path, String body) throws Exception {
        return mockMvc.perform(post(path).session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private static void assertTooManyRequests(ResultActions result, String path) throws Exception {
        result.andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.errorCode").value("E028"))
                .andExpect(jsonPath("$.message").value("Too many requests. Try again later"))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }
}
