package dev.agentworkshq.os.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.ApiTestSupport;
import dev.agentworkshq.os.TestcontainersConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = "management.health.mail.enabled=false")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class AccountSafetyApiTest extends ApiTestSupport {

    @AfterEach
    void removeSimulatedFailures() {
        jdbc.execute("DROP FUNCTION IF EXISTS take_address() CASCADE");
    }

    @Test
    void loggingOutADeactivatedAccountEndsTheSession() throws Exception {
        MockHttpSession session = signUp("jane@example.com", "Acme");
        jdbc.update("UPDATE users SET is_active = FALSE");

        send(session, post("/api/auth/logout"), null).andExpect(status().isNoContent());

        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void onlyTheOwnerIsMarkedAsOwner() throws Exception {
        MockHttpSession owner = signUp("anna@example.com", "Acme");
        long bob = addUser("bob@example.com", "ADMIN", 1);

        read(owner, "/api/members").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].owner").value(contains(true, false)));
        send(owner, org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .patch("/api/members/" + bob + "/role"), body("role", "LEAD"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.owner").value(false));
    }

    @Test
    void aDuplicateSignupDoesNotWriteTheAddressToTheLogs(CapturedOutput output) throws Exception {
        signUpAs("jane.private@example.com").andExpect(status().isCreated());

        signUpAs("jane.private@example.com").andExpect(status().isConflict());

        assertThat(output).doesNotContain("jane.private");
    }

    @Test
    void anAddressTakenDuringTheSignupIsAConflictThatStaysOutOfTheLogs(CapturedOutput output) throws Exception {
        // Stands for another signup that stores the address between the check and the insert.
        jdbc.execute("""
                CREATE OR REPLACE FUNCTION take_address() RETURNS trigger LANGUAGE plpgsql AS
                $$ BEGIN
                    RAISE unique_violation USING MESSAGE = 'duplicate key value',
                        DETAIL = 'Key (email)=(' || NEW.email || ') already exists.';
                END $$""");
        jdbc.execute("CREATE TRIGGER take_address BEFORE INSERT ON users "
                + "FOR EACH ROW EXECUTE FUNCTION take_address()");

        assertError(signUpAs("race.private@example.com"), 409, "E011", "/api/auth/signup");

        assertThat(output).doesNotContain("race.private");
    }

    private ResultActions signUpAs(String email) throws Exception {
        return mockMvc.perform(post("/api/auth/signup").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body("name", "Jane", "email", email, "password", PASSWORD, "orgName", "Acme")));
    }
}
