package dev.agentworkshq.os.core;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.ApiTestSupport;
import dev.agentworkshq.os.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

@SpringBootTest(properties = {
        "management.health.mail.enabled=false",
        "app.signup-enabled=true"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SignupEnabledConfigTest extends ApiTestSupport {

    @Test
    void anyoneCanReadThatSignupIsOpen() throws Exception {
        mockMvc.perform(get("/api/public/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.signupEnabled").value(true));
    }
}
