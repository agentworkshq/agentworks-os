package dev.agentworkshq.os.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.ApiTestSupport;
import dev.agentworkshq.os.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

// The counts live as long as the application, so every test uses addresses of its own. No mail server
// runs here: port 1 refuses connections, and invites are saved all the same.
@SpringBootTest(properties = {
        "management.health.mail.enabled=false",
        "spring.mail.host=127.0.0.1",
        "spring.mail.port=1",
        "app.rate-limit.window=1h",
        "app.rate-limit.login=3",
        "app.rate-limit.signup=2",
        "app.rate-limit.invite-resend=3",
        "app.rate-limit.forgot-password=2",
        "app.rate-limit.reset-password=2"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RequestLimitApiTest extends ApiTestSupport {

    private static final String LOGIN = "/api/auth/login";

    @Test
    void loginAttemptsAreLimitedPerEmailInAnyLetterCaseAndFailuresAreLoggedOnce() throws Exception {
        signUpFrom("10.1.0.1", "jane@example.com").andExpect(status().isCreated());

        for (int i = 1; i <= 3; i++) {
            assertError(logInFrom("10.1.1." + i, "jane@example.com", "wrong-password"), 401, "E010", LOGIN);
        }
        for (int i = 4; i <= 8; i++) {
            assertError(logInFrom("10.1.1." + i, "JANE@Example.com", PASSWORD), 429, "E028", LOGIN);
        }

        assertThat(actions()).containsExactly("SIGNUP", "LOGIN_FAILED");
    }

    @Test
    void loginAttemptsAreLimitedPerClientAddress() throws Exception {
        for (int i = 1; i <= 3; i++) {
            assertError(logInFrom("10.2.0.1", "nobody" + i + "@example.com", PASSWORD), 401, "E010", LOGIN);
        }

        assertError(logInFrom("10.2.0.1", "nobody4@example.com", PASSWORD), 429, "E028", LOGIN);
        assertError(logInFrom("10.2.0.2", "nobody4@example.com", PASSWORD), 401, "E010", LOGIN);
    }

    @Test
    void signupsAreLimitedPerClientAddress() throws Exception {
        signUpFrom("10.3.0.1", "one@example.com").andExpect(status().isCreated());
        signUpFrom("10.3.0.1", "two@example.com").andExpect(status().isCreated());

        assertError(signUpFrom("10.3.0.1", "three@example.com"), 429, "E028", "/api/auth/signup");

        assertThat(count("users")).isEqualTo(2);
        signUpFrom("10.3.0.2", "three@example.com").andExpect(status().isCreated());
    }

    @Test
    void oneInviteIsSentAgainOnlyOnceAMinuteAndAnAdministratorOnlySoOften() throws Exception {
        signUpFrom("10.4.0.1", "admin@example.com").andExpect(status().isCreated());
        MockHttpSession admin = new MockHttpSession();
        logInFrom("10.4.0.1", "admin@example.com", PASSWORD, admin).andExpect(status().isOk());
        insertInvite(1, "first@example.com", "MEMBER", null);
        insertInvite(1, "second@example.com", "MEMBER", null);

        resend(admin, 1).andExpect(status().isOk());
        assertError(resend(admin, 1), 429, "E028", "/api/invites/1/resend");
        resend(admin, 2).andExpect(status().isOk());

        // The fourth request of the administrator, whatever it asks for.
        assertError(resend(admin, 99), 429, "E028", "/api/invites/99/resend");
    }

    @Test
    void resetLinksAreLimitedPerEmailInAnyLetterCaseAndPerClientAddress() throws Exception {
        String path = "/api/auth/forgot-password";
        forgotFrom("10.5.0.1", "lost@example.com").andExpect(status().isOk());
        forgotFrom("10.5.0.2", "LOST@example.com").andExpect(status().isOk());
        assertError(forgotFrom("10.5.0.3", "Lost@Example.com"), 429, "E028", path);

        forgotFrom("10.5.1.1", "a@example.com").andExpect(status().isOk());
        forgotFrom("10.5.1.1", "b@example.com").andExpect(status().isOk());
        assertError(forgotFrom("10.5.1.1", "c@example.com"), 429, "E028", path);
    }

    @Test
    void passwordResetsAreLimitedPerClientAddress() throws Exception {
        String path = "/api/auth/reset-password";
        String json = body("token", "unknown", "password", PASSWORD);
        for (int i = 0; i < 2; i++) {
            assertError(postFrom("10.6.0.1", path, new MockHttpSession(), json), 404, "E034", path);
        }

        assertError(postFrom("10.6.0.1", path, new MockHttpSession(), json), 429, "E028", path);
        assertError(postFrom("10.6.0.2", path, new MockHttpSession(), json), 404, "E034", path);
    }

    private ResultActions forgotFrom(String address, String email) throws Exception {
        return postFrom(address, "/api/auth/forgot-password", new MockHttpSession(), body("email", email));
    }

    private ResultActions resend(MockHttpSession session, long inviteId) throws Exception {
        return send(session, post("/api/invites/" + inviteId + "/resend"), null);
    }

    private ResultActions signUpFrom(String address, String email) throws Exception {
        return postFrom(address, "/api/auth/signup", new MockHttpSession(),
                body("name", "Jane", "email", email, "password", PASSWORD, "orgName", "Acme"));
    }

    private ResultActions logInFrom(String address, String email, String password) throws Exception {
        return logInFrom(address, email, password, new MockHttpSession());
    }

    private ResultActions logInFrom(String address, String email, String password, MockHttpSession session)
            throws Exception {
        return postFrom(address, LOGIN, session, body("email", email, "password", password));
    }

    private ResultActions postFrom(String address, String path, MockHttpSession session, String json)
            throws Exception {
        return mockMvc.perform(post(path).session(session).with(csrf())
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }
}
