package dev.agentworkshq.os.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.ApiTestSupport;
import dev.agentworkshq.os.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

@SpringBootTest(properties = {
        "management.health.mail.enabled=false",
        "app.signup-enabled=false"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SignupDisabledApiTest extends ApiTestSupport {

    @Test
    void signupIsRefusedAndTheSettingIsPublic() throws Exception {
        mockMvc.perform(get("/api/public/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.signupEnabled").value(false));

        assertError(mockMvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body("name", "Jane", "email", "jane@example.com", "password", PASSWORD,
                        "orgName", "Acme"))), 403, "E035", "/api/auth/signup");

        assertThat(count("users")).isZero();
    }

    @Test
    void someoneInvitedCanStillCreateAnAccount() throws Exception {
        jdbc.update("""
                INSERT INTO users (created_on, updated_on, is_active, is_deleted, name, email, password_hash,
                                   email_verified)
                VALUES (now(), now(), TRUE, FALSE, 'Owner', 'owner@example.com', 'unused', TRUE)""");
        jdbc.update("""
                INSERT INTO organizations (created_on, updated_on, is_active, is_deleted, name, slug, owner_id)
                SELECT now(), now(), TRUE, FALSE, 'Acme', 'acme', id FROM users""");
        long orgId = jdbc.queryForObject("SELECT id FROM organizations", Long.class);
        jdbc.update("""
                INSERT INTO org_members (created_on, updated_on, is_active, is_deleted, org_id, user_id, role)
                SELECT now(), now(), TRUE, FALSE, ?, id, 'ADMIN' FROM users""", orgId);
        String token = insertInvite(orgId, "new@example.com", "MEMBER", null);

        send(new MockHttpSession(), post("/api/invites/accept"),
                body("token", token, "name", "New", "password", PASSWORD)).andExpect(status().isOk());

        assertThat(count("users")).isEqualTo(2);
    }
}
