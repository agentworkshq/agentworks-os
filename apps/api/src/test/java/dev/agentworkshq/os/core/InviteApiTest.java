package dev.agentworkshq.os.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetup;
import dev.agentworkshq.os.TestcontainersConfiguration;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.MimeMessage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

// The complete application with the security filter chain in place and a real mail server. The rate
// limits are far above what these tests need.
@SpringBootTest(properties = {
        "management.health.mail.enabled=false",
        "app.base-url=http://app.example.test/",
        "app.rate-limit.invite-create=1000",
        "app.rate-limit.invite-accept=1000"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class InviteApiTest {

    private static final String PASSWORD = "correct-horse-battery";
    private static final Pattern LINK =
            Pattern.compile("http://app\\.example\\.test/invite/accept\\?token=([A-Za-z0-9_-]+)");

    @RegisterExtension
    static final GreenMailExtension MAIL_SERVER =
            new GreenMailExtension(new ServerSetup(0, "127.0.0.1", ServerSetup.PROTOCOL_SMTP).dynamicPort())
                    .withPerMethodLifecycle(false);

    @DynamicPropertySource
    static void mailServer(DynamicPropertyRegistry registry) {
        registry.add("spring.mail.host", () -> "127.0.0.1");
        registry.add("spring.mail.port", () -> MAIL_SERVER.getSmtp().getPort());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JsonMapper jsonMapper;

    @MockitoSpyBean
    private JavaMailSender mailSender;

    /** Administrator of the first organization. */
    private MockHttpSession admin;
    private long adminId;

    @BeforeEach
    void freshOrganization() throws Exception {
        MAIL_SERVER.purgeEmailFromAllMailboxes();
        jdbc.execute("TRUNCATE invites, team_members, teams, products, activity_log, org_members, organizations, "
                + "users RESTART IDENTITY CASCADE");
        admin = signUp("admin@example.com", "Acme Labs");
        adminId = userId("admin@example.com");
    }

    @Test
    void creatingAnInviteStoresOnlyTheHashAndMailsTheLink(CapturedOutput output) throws Exception {
        Instant before = Instant.now();

        ResultActions created = invite(admin, "Sam@Example.com", "LEAD", null);

        created.andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/invites/1"))
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.email").value("sam@example.com"))
                .andExpect(jsonPath("$.data.role").value("LEAD"))
                .andExpect(jsonPath("$.data.teamId").value(nullValue()))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.invitedBy").value(adminId))
                .andExpect(jsonPath("$.metadata.emailSent").value(true));

        String token = mailedToken("sam@example.com");
        assertThat(token).hasSize(43);
        Map<String, Object> row = jdbc.queryForMap("SELECT * FROM invites");
        assertThat(row)
                .containsEntry("org_id", 1L)
                .containsEntry("email", "sam@example.com")
                .containsEntry("status", "PENDING")
                .containsEntry("token_hash", sha256(token));
        assertThat(row.values()).noneMatch(value -> String.valueOf(value).contains(token));
        assertThat(expiresAt(1)).isBetween(before.plus(Duration.ofDays(7)).minusSeconds(1),
                Instant.now().plus(Duration.ofDays(7)).plusSeconds(1));
        assertNoSecret(created, token);
        assertThat(activity("INVITE_SENT")).containsEntry("detail", "1").containsEntry("user_id", adminId);
        assertThat(jdbc.queryForList("SELECT detail FROM activity_log", String.class))
                .noneMatch(detail -> detail != null && detail.contains(token));
        assertThat(output).doesNotContain(token, sha256(token));
    }

    @Test
    void mailNamesTheOrganizationRoleAndExpiryInTextAndHtml() throws Exception {
        jdbc.update("UPDATE organizations SET name = 'Tom & <Jerry>'");

        invite(admin, "sam@example.com", "MEMBER", null).andExpect(status().isCreated());

        MimeMessage mail = MAIL_SERVER.getReceivedMessages()[0];
        assertThat(mail.getSubject()).isEqualTo("Invitation to join Tom & <Jerry>");
        assertThat(mail.getFrom()[0].toString()).isEqualTo("no-reply@localhost");
        List<String> plain = parts(mail, "text/plain");
        List<String> html = parts(mail, "text/html");
        String year = String.valueOf(expiresAt(1).atZone(java.time.ZoneOffset.UTC).getYear());
        assertThat(plain).singleElement().asString()
                .contains("Tom & <Jerry>", "MEMBER", "expires on", year, "UTC", "/invite/accept?token=");
        assertThat(html).singleElement().asString()
                .contains("Tom &amp; &lt;Jerry&gt;", "MEMBER", "expires on", year, "href=\"http://app.example.test/")
                .doesNotContain("<Jerry>");
    }

    @Test
    void lineBreaksInTheOrganizationNameAddNoHeadersOrLinesToTheMail() throws Exception {
        jdbc.update("UPDATE organizations SET name = ?",
                "Acme\r\nBcc: spy@example.com\u2028Click\u0007here " + "x".repeat(40));

        invite(admin, "sam@example.com", "MEMBER", null).andExpect(status().isCreated());

        assertThat(MAIL_SERVER.getReceivedMessages()).hasSize(1);
        MimeMessage mail = MAIL_SERVER.getReceivedMessages()[0];
        String name = "Acme Bcc: spy@example.com Click here " + "x".repeat(40);
        assertThat(mail.getSubject()).isEqualTo("Invitation to join " + name);
        assertThat(mail.getHeader("Bcc")).isNull();
        assertThat(parts(mail, "text/plain").getFirst()).contains("join " + name + " on AgentWorks OS");
        assertThat(parts(mail, "text/html").getFirst()).contains("<strong>" + name + "</strong>");
    }

    @Test
    void aMailFailureKeepsTheInviteAndIsReported(CapturedOutput output) throws Exception {
        doThrow(new MailSendException("refused for sam@example.com"))
                .when(mailSender).send(any(MimeMessage.class));

        invite(admin, "sam@example.com", "MEMBER", null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.metadata.emailSent").value(false));
        send(admin, post("/api/invites/1/resend"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metadata.emailSent").value(false));

        assertThat(count("invites")).isOne();
        assertThat(output).contains("Mail for invite 1 could not be sent").doesNotContain("refused for");
    }

    @Test
    void aSecondPendingInviteForAnAddressIsAConflict() throws Exception {
        invite(admin, "sam@example.com", "MEMBER", null).andExpect(status().isCreated());

        assertError(invite(admin, "SAM@example.com", "ADMIN", null), 409, "E021", "/api/invites");

        assertThat(count("invites")).isOne();
        assertThat(MAIL_SERVER.getReceivedMessages()).hasSize(1);
    }

    @Test
    void invitingAMemberOfTheOrganizationIsAConflict() throws Exception {
        addUser("member@example.com", "MEMBER");

        assertError(invite(admin, "Member@example.com", "LEAD", null), 409, "E020", "/api/invites");
        assertError(invite(admin, "admin@example.com", "MEMBER", null), 409, "E020", "/api/invites");

        assertThat(count("invites")).isZero();
    }

    @Test
    void anExpiredInviteDoesNotBlockANewOne() throws Exception {
        invite(admin, "sam@example.com", "MEMBER", null).andExpect(status().isCreated());
        expire(1);

        invite(admin, "sam@example.com", "MEMBER", null).andExpect(status().isCreated());

        assertThat(jdbc.queryForList("SELECT status FROM invites ORDER BY id", String.class))
                .containsExactly("EXPIRED", "PENDING");
        // The old invite cannot be opened again beside the new one.
        assertError(send(admin, post("/api/invites/1/resend"), null), 409, "E021", "/api/invites/1/resend");
    }

    @Test
    void theTeamMustExistInTheOrganization() throws Exception {
        MockHttpSession other = signUp("other@example.com", "Other");
        long foreignTeam = createTeam(other);
        long deletedTeam = createTeam(admin);
        jdbc.update("UPDATE teams SET is_deleted = TRUE WHERE id = ?", deletedTeam);

        for (long team : new long[] {foreignTeam, deletedTeam, 999}) {
            assertError(invite(admin, "sam@example.com", "MEMBER", team), 404, "E013", "/api/invites");
        }
        assertThat(count("invites")).isZero();
    }

    @Test
    void invalidInviteRequestsListTheFields() throws Exception {
        assertError(send(admin, post("/api/invites"), body("email", "not-an-address")), 400, "E005",
                "/api/invites")
                .andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("email", "role")));
        assertError(send(admin, post("/api/invites"), body("email", "sam@example.com", "role", "OWNER")),
                400, "E006", "/api/invites");
    }

    @Test
    void membersAndLeadsGet403OnEveryManagementEndpoint() throws Exception {
        invite(admin, "sam@example.com", "MEMBER", null).andExpect(status().isCreated());
        for (String role : List.of("MEMBER", "LEAD")) {
            String email = role.toLowerCase() + "@example.com";
            addUser(email, role);
            MockHttpSession session = logIn(email);

            assertError(invite(session, "new@example.com", "MEMBER", null), 403, "E004", "/api/invites");
            assertError(read(session, "/api/invites"), 403, "E004", "/api/invites");
            assertError(send(session, post("/api/invites/1/resend"), null), 403, "E004",
                    "/api/invites/1/resend");
            assertError(send(session, delete("/api/invites/1"), null), 403, "E004", "/api/invites/1");
        }
        assertThat(count("invites")).isOne();
        assertThat(jdbc.queryForObject("SELECT status FROM invites", String.class)).isEqualTo("PENDING");
    }

    @Test
    void managementEndpointsNeedALogin() throws Exception {
        MockHttpSession anonymous = new MockHttpSession();

        assertError(invite(anonymous, "sam@example.com", "MEMBER", null), 401, "E003", "/api/invites");
        assertError(read(anonymous, "/api/invites"), 401, "E003", "/api/invites");
        assertError(send(anonymous, post("/api/invites/1/resend"), null), 401, "E003", "/api/invites/1/resend");
        assertError(send(anonymous, delete("/api/invites/1"), null), 401, "E003", "/api/invites/1");
    }

    @Test
    void listIsPaginatedNewestFirstAndShowsOverdueInvitesAsExpired() throws Exception {
        for (String name : List.of("one", "two", "three")) {
            invite(admin, name + "@example.com", "MEMBER", null).andExpect(status().isCreated());
        }
        String firstToken = mailedToken("one@example.com");
        expire(1);

        ResultActions first = read(admin, "/api/invites?size=2");
        first.andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].email")
                        .value(contains("three@example.com", "two@example.com")))
                .andExpect(jsonPath("$.metadata.currentPage").value(0))
                .andExpect(jsonPath("$.metadata.pageSize").value(2))
                .andExpect(jsonPath("$.metadata.totalPages").value(2))
                .andExpect(jsonPath("$.metadata.totalItems").value(3));
        ResultActions second = read(admin, "/api/invites?size=2&page=1");
        second.andExpect(jsonPath("$.data[*].status").value(contains("EXPIRED")));
        assertNoSecret(second, firstToken);
        // Reading does not change what is stored.
        assertThat(jdbc.queryForObject("SELECT status FROM invites WHERE id = 1", String.class))
                .isEqualTo("PENDING");
        assertError(read(admin, "/api/invites?size=101"), 400, "E019", "/api/invites");
    }

    @Test
    void anotherOrganizationCannotSeeOrChangeAnInvite() throws Exception {
        invite(admin, "sam@example.com", "MEMBER", null).andExpect(status().isCreated());
        MockHttpSession other = signUp("other@example.com", "Other");

        read(other, "/api/invites").andExpect(jsonPath("$.metadata.totalItems").value(0));
        assertError(send(other, post("/api/invites/1/resend"), null), 404, "E023", "/api/invites/1/resend");
        assertError(send(other, delete("/api/invites/1"), null), 404, "E023", "/api/invites/1");
    }

    @Test
    void resendingReplacesTheTokenAndRestartsTheExpiry() throws Exception {
        invite(admin, "sam@example.com", "MEMBER", null).andExpect(status().isCreated());
        String oldToken = mailedToken("sam@example.com");
        expire(1);
        MAIL_SERVER.purgeEmailFromAllMailboxes();

        ResultActions resent = send(admin, post("/api/invites/1/resend"), null);

        resent.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.metadata.emailSent").value(true));
        String newToken = mailedToken("sam@example.com");
        assertThat(newToken).isNotEqualTo(oldToken);
        assertNoSecret(resent, newToken);
        assertThat(jdbc.queryForObject("SELECT token_hash FROM invites", String.class))
                .isEqualTo(sha256(newToken));
        assertThat(expiresAt(1)).isAfter(Instant.now().plus(Duration.ofDays(6)));
        assertThat(activity("INVITE_RESENT")).containsEntry("detail", "1");
        assertError(info(oldToken), 404, "E022", "/api/invites/info");
        assertError(accept(new MockHttpSession(), oldToken, "Sam", PASSWORD), 404, "E022", "/api/invites/accept");
        info(newToken).andExpect(status().isOk());
    }

    @Test
    void revokingChangesTheStatusAndKeepsTheRow() throws Exception {
        invite(admin, "sam@example.com", "MEMBER", null).andExpect(status().isCreated());

        send(admin, delete("/api/invites/1"), null)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        assertThat(jdbc.queryForMap("SELECT * FROM invites"))
                .containsEntry("status", "REVOKED")
                .containsEntry("is_deleted", false);
        assertThat(activity("INVITE_REVOKED")).containsEntry("detail", "1");
        assertError(send(admin, delete("/api/invites/1"), null), 409, "E025", "/api/invites/1");
        assertError(send(admin, post("/api/invites/1/resend"), null), 409, "E024", "/api/invites/1/resend");
        invite(admin, "sam@example.com", "MEMBER", null).andExpect(status().isCreated());
    }

    @Test
    void anExpiredInviteCannotBeRevoked() throws Exception {
        invite(admin, "sam@example.com", "MEMBER", null).andExpect(status().isCreated());
        expire(1);

        assertError(send(admin, delete("/api/invites/1"), null), 409, "E025", "/api/invites/1");
    }

    @Test
    void infoDescribesAPendingInviteToAnyoneHoldingTheLink() throws Exception {
        invite(admin, "sam@example.com", "LEAD", null).andExpect(status().isCreated());
        String token = mailedToken("sam@example.com");

        ResultActions result = info(token);

        result.andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.data.email").value("sam@example.com"))
                .andExpect(jsonPath("$.data.orgName").value("Acme Labs"))
                .andExpect(jsonPath("$.data.role").value("LEAD"))
                .andExpect(jsonPath("$.data.userExists").value(false));
        assertNoSecret(result, token);

        signUp("sam@example.com", "Sam's");
        info(token).andExpect(jsonPath("$.data.userExists").value(true));
    }

    @Test
    void unknownExpiredRevokedAndUsedTokensGetTheSameAnswer() throws Exception {
        invite(admin, "expired@example.com", "MEMBER", null).andExpect(status().isCreated());
        invite(admin, "revoked@example.com", "MEMBER", null).andExpect(status().isCreated());
        invite(admin, "used@example.com", "MEMBER", null).andExpect(status().isCreated());
        String used = mailedToken("used@example.com");
        accept(new MockHttpSession(), used, "Used", PASSWORD).andExpect(status().isOk());
        expire(1);
        send(admin, delete("/api/invites/2"), null).andExpect(status().isNoContent());
        List<String> tokens = List.of("unknown-token", mailedToken("expired@example.com"),
                mailedToken("revoked@example.com"), used);

        List<JsonNode> lookups = new ArrayList<>();
        List<JsonNode> acceptances = new ArrayList<>();
        for (String token : tokens) {
            ResultActions lookup = info(token);
            assertError(lookup, 404, "E022", "/api/invites/info");
            assertNoSecret(lookup, token);
            lookups.add(withoutTimestamp(lookup));

            ResultActions acceptance = accept(new MockHttpSession(), token, "Name", PASSWORD);
            assertError(acceptance, 404, "E022", "/api/invites/accept");
            assertNoSecret(acceptance, token);
            acceptances.add(withoutTimestamp(acceptance));
        }

        assertThat(lookups).containsOnly(lookups.getFirst());
        assertThat(acceptances).containsOnly(acceptances.getFirst());
        assertThat(count("users")).isEqualTo(2);
    }

    @Test
    void aNewUserWhoAcceptsBecomesAMemberAndIsLoggedIn(CapturedOutput output) throws Exception {
        invite(admin, "sam@example.com", "LEAD", null).andExpect(status().isCreated());
        String token = mailedToken("sam@example.com");
        MockHttpSession session = new MockHttpSession();

        ResultActions accepted = accept(session, token, "  Sam Lee ", PASSWORD);

        accepted.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.name").value("Sam Lee"))
                .andExpect(jsonPath("$.data.user.email").value("sam@example.com"))
                .andExpect(jsonPath("$.data.organization.name").value("Acme Labs"))
                .andExpect(jsonPath("$.data.role").value("LEAD"));
        assertNoSecret(accepted, token);
        long sam = userId("sam@example.com");
        assertThat(jdbc.queryForMap("SELECT * FROM users WHERE id = ?", sam))
                .containsEntry("email_verified", true)
                .containsEntry("is_active", true);
        assertThat(jdbc.queryForMap("SELECT * FROM org_members WHERE user_id = ?", sam))
                .containsEntry("org_id", 1L)
                .containsEntry("role", "LEAD")
                .containsEntry("is_deleted", false);
        Map<String, Object> invite = jdbc.queryForMap("SELECT * FROM invites");
        assertThat(invite).containsEntry("status", "ACCEPTED");
        assertThat(invite.get("accepted_at")).isNotNull();
        assertThat(activity("INVITE_ACCEPTED"))
                .containsEntry("detail", "1")
                .containsEntry("user_id", sam)
                .containsEntry("org_id", 1L);
        read(session, "/api/auth/me").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.id").value(sam))
                .andExpect(jsonPath("$.data.organization.id").value(1));
        logIn("sam@example.com");
        assertThat(count("organizations")).isOne();
        assertThat(count("team_members")).isZero();
        assertThat(output).doesNotContain(token, PASSWORD);
    }

    @Test
    void aNewUserNeedsANameAndAPasswordOfAtLeastEightCharacters() throws Exception {
        invite(admin, "sam@example.com", "MEMBER", null).andExpect(status().isCreated());
        String token = mailedToken("sam@example.com");

        assertError(accept(new MockHttpSession(), token, null, PASSWORD), 400, "E027", "/api/invites/accept");
        assertError(accept(new MockHttpSession(), token, "Sam", null), 400, "E027", "/api/invites/accept");
        assertError(accept(new MockHttpSession(), token, " ", PASSWORD), 400, "E027", "/api/invites/accept");
        assertError(accept(new MockHttpSession(), token, "Sam", "short"), 400, "E005", "/api/invites/accept")
                .andExpect(jsonPath("$.errors[0].field").value("password"));

        assertThat(count("users")).isOne();
        info(token).andExpect(status().isOk());
    }

    @Test
    void acceptingNeedsTheCsrfToken() throws Exception {
        invite(admin, "sam@example.com", "MEMBER", null).andExpect(status().isCreated());

        ResultActions result = mockMvc.perform(post("/api/invites/accept")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(
                        body("token", mailedToken("sam@example.com"), "name", "Sam", "password", PASSWORD))));

        assertError(result, 403, "E004", "/api/invites/accept");
        assertThat(count("users")).isOne();
    }

    @Test
    void anExistingUserMustBeLoggedInWithTheInvitedAddress() throws Exception {
        MockHttpSession sam = signUp("sam@example.com", "Sam's");
        MockHttpSession kim = signUp("kim@example.com", "Kim's");
        invite(admin, "sam@example.com", "MEMBER", null).andExpect(status().isCreated());
        String token = mailedToken("sam@example.com");

        assertError(accept(new MockHttpSession(), token, null, null), 403, "E026", "/api/invites/accept");
        // A name and password do not replace logging in.
        assertError(accept(new MockHttpSession(), token, "Sam", PASSWORD), 403, "E026", "/api/invites/accept");
        assertError(accept(kim, token, null, null), 403, "E026", "/api/invites/accept");
        assertError(accept(admin, token, null, null), 403, "E026", "/api/invites/accept");
        assertThat(count("org_members")).isEqualTo(3);
        // Sam is an active member of an organization already, and belongs to one at a time.
        assertError(accept(sam, token, null, null), 409, "E030", "/api/invites/accept");
        assertThat(count("org_members")).isEqualTo(3);
        jdbc.update("UPDATE org_members SET is_active = FALSE WHERE org_id = 2 AND user_id = ?",
                userId("sam@example.com"));

        accept(sam, token, null, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.organization.id").value(1))
                .andExpect(jsonPath("$.data.role").value("MEMBER"));

        assertThat(count("users")).isEqualTo(3);
        assertThat(count("org_members")).isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT status FROM invites", String.class)).isEqualTo("ACCEPTED");
    }

    @Test
    void theInvitedTeamGetsTheNewMember() throws Exception {
        long team = createTeam(admin);
        invite(admin, "sam@example.com", "MEMBER", team).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.teamId").value(team));

        accept(new MockHttpSession(), mailedToken("sam@example.com"), "Sam", PASSWORD).andExpect(status().isOk());

        assertThat(jdbc.queryForMap("SELECT * FROM team_members"))
                .containsEntry("team_id", team)
                .containsEntry("user_id", userId("sam@example.com"))
                .containsEntry("role", "MEMBER")
                .containsEntry("is_deleted", false);
        read(admin, "/api/teams/" + team + "/members")
                .andExpect(jsonPath("$.data[*].userEmail").value(contains("sam@example.com")));
    }

    @Test
    void aTeamDeletedAfterTheInviteDoesNotStopTheAcceptance() throws Exception {
        long team = createTeam(admin);
        invite(admin, "sam@example.com", "MEMBER", team).andExpect(status().isCreated());
        send(admin, delete("/api/teams/" + team), null).andExpect(status().isNoContent());

        accept(new MockHttpSession(), mailedToken("sam@example.com"), "Sam", PASSWORD).andExpect(status().isOk());

        assertThat(count("org_members")).isEqualTo(2);
        assertThat(count("team_members")).isZero();
    }

    @Test
    void aRemovedMemberWhoIsInvitedAgainGetsTheOldMembershipBack() throws Exception {
        long team = createTeam(admin);
        MockHttpSession sam = signUp("sam@example.com", "Sam's");
        long samId = userId("sam@example.com");
        jdbc.update("INSERT INTO org_members (created_on, updated_on, is_active, is_deleted, org_id, user_id, role) "
                + "VALUES (now(), now(), FALSE, TRUE, 1, ?, 'ADMIN')", samId);
        long oldRow = jdbc.queryForObject("SELECT id FROM org_members WHERE org_id = 1 AND user_id = ?",
                Long.class, samId);
        jdbc.update("INSERT INTO team_members (created_on, updated_on, is_active, is_deleted, team_id, user_id, role) "
                + "VALUES (now(), now(), TRUE, TRUE, ?, ?, 'LEAD')", team, samId);

        jdbc.update("UPDATE org_members SET is_active = FALSE WHERE org_id = 2 AND user_id = ?", samId);

        invite(admin, "sam@example.com", "MEMBER", team).andExpect(status().isCreated());
        accept(sam, mailedToken("sam@example.com"), null, null).andExpect(status().isOk());

        assertThat(jdbc.queryForList("SELECT * FROM org_members WHERE org_id = 1 AND user_id = ?", samId))
                .singleElement()
                .satisfies(row -> assertThat(row)
                        .containsEntry("id", oldRow)
                        .containsEntry("role", "MEMBER")
                        .containsEntry("is_active", true)
                        .containsEntry("is_deleted", false));
        assertThat(jdbc.queryForMap("SELECT * FROM team_members"))
                .containsEntry("role", "MEMBER")
                .containsEntry("is_deleted", false);
    }

    private MockHttpSession signUp(String email, String orgName) throws Exception {
        send(new MockHttpSession(), post("/api/auth/signup"),
                body("name", "Person", "email", email, "password", PASSWORD, "orgName", orgName))
                .andExpect(status().isCreated());
        return logIn(email);
    }

    private MockHttpSession logIn(String email) throws Exception {
        MockHttpSession session = new MockHttpSession();
        send(session, post("/api/auth/login"), body("email", email, "password", PASSWORD))
                .andExpect(status().isOk());
        return session;
    }

    /** Adds an account that belongs to the first organization only. */
    private void addUser(String email, String role) {
        jdbc.update("INSERT INTO users (created_on, updated_on, is_active, is_deleted, name, email, password_hash) "
                + "SELECT now(), now(), TRUE, FALSE, 'Person', ?, password_hash FROM users WHERE id = ?",
                email, adminId);
        jdbc.update("INSERT INTO org_members (created_on, updated_on, is_active, is_deleted, org_id, user_id, role) "
                + "VALUES (now(), now(), TRUE, FALSE, 1, ?, ?)", userId(email), role);
    }

    private long createTeam(MockHttpSession session) throws Exception {
        long product = createdId(send(session, post("/api/products"), body("name", "Product")));
        return createdId(send(session, post("/api/products/" + product + "/teams"), body("name", "Team")));
    }

    private long createdId(ResultActions result) throws Exception {
        result.andExpect(status().isCreated());
        return json(result).get("data").get("id").asLong();
    }

    private ResultActions invite(MockHttpSession session, String email, String role, Long teamId) throws Exception {
        return send(session, post("/api/invites"), body("email", email, "role", role, "teamId", teamId));
    }

    private ResultActions info(String token) throws Exception {
        return mockMvc.perform(get("/api/invites/info").param("token", token));
    }

    private ResultActions accept(MockHttpSession session, String token, String name, String password)
            throws Exception {
        return send(session, post("/api/invites/accept"),
                body("token", token, "name", name, "password", password));
    }

    private ResultActions read(MockHttpSession session, String path) throws Exception {
        return mockMvc.perform(get(path).session(session));
    }

    private ResultActions send(MockHttpSession session, MockHttpServletRequestBuilder request,
                               Map<String, Object> body) throws Exception {
        request.session(session).with(csrf());
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(jsonMapper.writeValueAsString(body));
        }
        return mockMvc.perform(request);
    }

    /** Pairs of name and value. A {@code null} value leaves the field out. */
    private static Map<String, Object> body(Object... pairs) {
        Map<String, Object> body = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            if (pairs[i + 1] != null) {
                body.put((String) pairs[i], pairs[i + 1]);
            }
        }
        return body;
    }

    private JsonNode json(ResultActions result) throws Exception {
        return jsonMapper.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private JsonNode withoutTimestamp(ResultActions result) throws Exception {
        ObjectNode body = (ObjectNode) json(result);
        body.remove("timestamp");
        return body;
    }

    /** The token in the link of the latest mail to the address. */
    private String mailedToken(String recipient) throws Exception {
        MimeMessage[] messages = MAIL_SERVER.getReceivedMessages();
        for (int i = messages.length - 1; i >= 0; i--) {
            if (messages[i].getAllRecipients()[0].toString().equals(recipient)) {
                Matcher link = LINK.matcher(parts(messages[i], "text/plain").getFirst());
                assertThat(link.find()).isTrue();
                return link.group(1);
            }
        }
        throw new AssertionError("No mail was sent to " + recipient);
    }

    private static List<String> parts(Part part, String type) throws MessagingException, IOException {
        List<String> found = new ArrayList<>();
        if (part.getContent() instanceof Multipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                found.addAll(parts(multipart.getBodyPart(i), type));
            }
        } else if (part.isMimeType(type)) {
            found.add((String) part.getContent());
        }
        return found;
    }

    private static void assertNoSecret(ResultActions result, String token) throws Exception {
        assertThat(result.andReturn().getResponse().getContentAsString())
                .isNotEmpty()
                .doesNotContain(token, sha256(token), "tokenHash", "token_hash", "passwordHash", "$2a$",
                        PASSWORD, "\"active\"", "\"deleted\"");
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

    private static String sha256(String text) throws NoSuchAlgorithmException {
        return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
    }

    private void expire(long inviteId) {
        jdbc.update("UPDATE invites SET expires_at = now() - INTERVAL '1 minute' WHERE id = ?", inviteId);
    }

    private Instant expiresAt(long inviteId) {
        return jdbc.queryForObject("SELECT expires_at FROM invites WHERE id = ?", java.sql.Timestamp.class, inviteId)
                .toInstant();
    }

    private Map<String, Object> activity(String action) {
        return jdbc.queryForMap("SELECT * FROM activity_log WHERE action = ?", action);
    }

    private long userId(String email) {
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }
}
