package dev.agentworkshq.os.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetup;
import dev.agentworkshq.os.ApiTestSupport;
import dev.agentworkshq.os.TestcontainersConfiguration;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = {
        "management.health.mail.enabled=false",
        "app.base-url=http://app.example.test"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class PasswordResetApiTest extends ApiTestSupport {

    private static final String FORGOT = "/api/auth/forgot-password";
    private static final String RESET = "/api/auth/reset-password";
    private static final String NEW_PASSWORD = "another-long-password";
    private static final Pattern LINK =
            Pattern.compile("http://app\\.example\\.test/reset-password\\?token=([A-Za-z0-9_-]{43})");

    @RegisterExtension
    static final GreenMailExtension MAIL_SERVER =
            new GreenMailExtension(new ServerSetup(0, "127.0.0.1", ServerSetup.PROTOCOL_SMTP).dynamicPort())
                    .withPerMethodLifecycle(false);

    @DynamicPropertySource
    static void mailServer(DynamicPropertyRegistry registry) {
        registry.add("spring.mail.host", () -> "127.0.0.1");
        registry.add("spring.mail.port", () -> MAIL_SERVER.getSmtp().getPort());
    }

    private MockHttpSession session;

    @BeforeEach
    void anAccount() throws Exception {
        MAIL_SERVER.purgeEmailFromAllMailboxes();
        session = signUp("jane@example.com", "Acme");
    }

    @Test
    void theMailedLinkSetsANewPasswordOnceAndEndsEarlierSessions(CapturedOutput output) throws Exception {
        String token = requestToken("Jane@Example.com");
        String hash = jdbc.queryForObject("SELECT token_hash FROM password_reset_tokens", String.class);
        assertThat(hash).isEqualTo(HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))));

        ResultActions changed = reset(token, NEW_PASSWORD).andExpect(status().isNoContent());
        assertThat(changed.andReturn().getResponse().getContentAsString()).isEmpty();

        read(session, "/api/auth/me").andExpect(status().isUnauthorized());
        assertThat(session.isInvalid()).isTrue();
        assertError(logInWith(PASSWORD), 401, "E010", "/api/auth/login");
        logInWith(NEW_PASSWORD).andExpect(status().isOk());
        assertError(reset(token, "a-third-long-password"), 400, "E034", RESET);
        assertThat(actions()).contains("PASSWORD_RESET_REQUESTED", "PASSWORD_RESET_COMPLETED");
        assertThat(output.toString().toLowerCase())
                .doesNotContain(token.toLowerCase(), hash, NEW_PASSWORD, "jane@example.com");
    }

    @Test
    void knownAndUnknownAddressesGetTheSameAnswer() throws Exception {
        assertThat(withoutTime(forgot("jane@example.com").andExpect(status().isOk())))
                .isEqualTo(withoutTime(forgot("nobody@example.com").andExpect(status().isOk())))
                .doesNotContain("jane", "token");
        assertThat(MAIL_SERVER.waitForIncomingEmail(5000, 1)).isTrue();
    }

    @Test
    void unknownUsedAndExpiredLinksGetTheSameError() throws Exception {
        String used = requestToken("jane@example.com");
        reset(used, NEW_PASSWORD).andExpect(status().isNoContent());
        MAIL_SERVER.purgeEmailFromAllMailboxes();
        String expired = requestToken("jane@example.com");
        jdbc.update("UPDATE password_reset_tokens SET expires_at = now() - INTERVAL '1 minute' "
                + "WHERE used_at IS NULL");

        String unknown = withoutTime(reset("x".repeat(200), NEW_PASSWORD).andExpect(status().isBadRequest()));

        assertThat(withoutTime(reset(used, NEW_PASSWORD))).isEqualTo(unknown);
        assertThat(withoutTime(reset(expired, NEW_PASSWORD))).isEqualTo(unknown);
    }

    @Test
    void twoSimultaneousRequestsCannotBothUseALink() throws Exception {
        String token = requestToken("jane@example.com");
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> attempt = () -> {
            start.await();
            return reset(token, NEW_PASSWORD).andReturn().getResponse().getStatus();
        };

        try (ExecutorService callers = Executors.newFixedThreadPool(2)) {
            Future<Integer> first = callers.submit(attempt);
            Future<Integer> second = callers.submit(attempt);
            start.countDown();

            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(204, 400);
        }
        assertThat(jdbc.queryForObject("SELECT password_version FROM users", Integer.class)).isOne();
    }

    @Test
    void aSessionStartedAfterTheResetStaysValid() throws Exception {
        reset(requestToken("jane@example.com"), NEW_PASSWORD).andExpect(status().isNoContent());
        MockHttpSession fresh = new MockHttpSession();
        mockMvc.perform(post("/api/auth/login").session(fresh).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body("email", "jane@example.com", "password", NEW_PASSWORD))).andExpect(status().isOk());

        read(fresh, "/api/auth/me").andExpect(status().isOk());
    }

    @Test
    void anUnknownOrDeactivatedAccountGetsTheSameAnswerAndNoMail() throws Exception {
        addUser("off@example.com", "MEMBER", 1);
        jdbc.update("UPDATE users SET is_active = FALSE WHERE email = 'off@example.com'");

        forgot("nobody@example.com").andExpect(status().isOk());
        forgot("off@example.com").andExpect(status().isOk());
        requestToken("jane@example.com");

        // Requests are handled in order, so the two before have been dealt with.
        assertThat(MAIL_SERVER.getReceivedMessages()).hasSize(1);
        assertThat(count("password_reset_tokens")).isOne();
    }

    @Test
    void onlyTheNewestLinkWorksAndOnlyUntilItExpires() throws Exception {
        String first = requestToken("jane@example.com");
        MAIL_SERVER.purgeEmailFromAllMailboxes();
        String second = requestToken("jane@example.com");

        assertError(reset(first, NEW_PASSWORD), 400, "E034", RESET);
        jdbc.update("UPDATE password_reset_tokens SET expires_at = now() - INTERVAL '1 minute'");
        assertError(reset(second, NEW_PASSWORD), 400, "E034", RESET);

        logInWith(PASSWORD).andExpect(status().isOk());
    }

    @Test
    void aShortPasswordIsRefusedAndKeepsTheLinkUsable() throws Exception {
        String token = requestToken("jane@example.com");

        assertError(reset(token, "short"), 400, "E005", RESET);

        reset(token, NEW_PASSWORD).andExpect(status().isNoContent());
    }

    @Test
    void controlCharactersInTheNameAddNoLinesToTheMail() throws Exception {
        jdbc.update("UPDATE users SET name = ?", "Jane\r\nBcc: spy@example.com\u2028Doe\u0007");

        requestToken("jane@example.com");

        MimeMessage mail = MAIL_SERVER.getReceivedMessages()[0];
        assertThat(mail.getSubject()).isEqualTo("Reset your AgentWorks OS password");
        assertThat(mail.getHeader("Bcc")).isNull();
        assertThat(GreenMailUtil.getBody(mail)).contains("Hello Jane Bcc: spy@example.com Doe,");
    }

    private static String withoutTime(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString().replaceAll("\"timestamp\":\"[^\"]+\"", "");
    }

    private String requestToken(String email) throws Exception {
        forgot(email).andExpect(status().isOk());
        assertThat(MAIL_SERVER.waitForIncomingEmail(5000, 1)).isTrue();
        MimeMessage[] messages = MAIL_SERVER.getReceivedMessages();
        // The body is encoded for transport: soft line breaks and "=3D" are undone before searching.
        String text = GreenMailUtil.getBody(messages[messages.length - 1]).replaceAll("=\r?\n", "")
                .replace("=3D", "=");
        Matcher link = LINK.matcher(text);
        assertThat(link.find()).isTrue();
        return link.group(1);
    }

    private ResultActions forgot(String email) throws Exception {
        return anonymous(FORGOT, body("email", email));
    }

    private ResultActions reset(String token, String password) throws Exception {
        return anonymous(RESET, body("token", token, "password", password));
    }

    private ResultActions logInWith(String password) throws Exception {
        return anonymous("/api/auth/login", body("email", "jane@example.com", "password", password));
    }

    private ResultActions anonymous(String path, String json) throws Exception {
        return mockMvc.perform(post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
