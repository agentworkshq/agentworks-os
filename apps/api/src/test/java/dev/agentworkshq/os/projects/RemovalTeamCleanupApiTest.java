package dev.agentworkshq.os.projects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.ApiTestSupport;
import dev.agentworkshq.os.TestcontainersConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;

@SpringBootTest(properties = "management.health.mail.enabled=false")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class RemovalTeamCleanupApiTest extends ApiTestSupport {

    private MockHttpSession owner;
    private long sam;
    private long kim;
    private long team;

    @BeforeEach
    void aTeamLedByALead() throws Exception {
        owner = signUp("owner@example.com", "Acme");
        sam = addUser("sam@example.com", "LEAD", 1);
        kim = addUser("kim@example.com", "MEMBER", 1);
        send(owner, post("/api/products"), body("name", "Product")).andExpect(status().isCreated());
        send(owner, post("/api/products/1/teams"), body("name", "Team", "leadUserId", sam))
                .andExpect(status().isCreated());
        team = jdbc.queryForObject("SELECT id FROM teams", Long.class);
        send(owner, post("/api/teams/" + team + "/members"), body("userId", sam)).andExpect(status().isCreated());
    }

    @AfterEach
    void removeSimulatedFailures() {
        jdbc.execute("DROP FUNCTION IF EXISTS refuse_change() CASCADE");
    }

    @Test
    void aRemovedLeadWhoIsInvitedAgainAsLeadCannotManageTheTeam() throws Exception {
        send(owner, delete("/api/members/" + sam), null).andExpect(status().isNoContent());
        assertThat(leadOfTheTeam()).isNull();

        MockHttpSession session = logIn("sam@example.com");
        accept(session, insertInvite(1, "sam@example.com", "LEAD", null)).andExpect(status().isOk());

        String path = "/api/teams/" + team + "/members";
        assertForbidden(send(session, post(path), body("userId", kim)), path);
        assertThat(leadOfTheTeam()).isNull();
    }

    @Test
    void theRemovalIsUndoneWhenTheTeamCleanupFails() throws Exception {
        refuse("UPDATE", "team_members");

        assertError(send(owner, delete("/api/members/" + sam), null), 500, "E007", "/api/members/" + sam);

        assertThat(jdbc.queryForObject("SELECT is_deleted FROM org_members WHERE user_id = ?", Boolean.class, sam))
                .isFalse();
        assertThat(jdbc.queryForObject("SELECT is_deleted FROM team_members WHERE user_id = ?", Boolean.class, sam))
                .isFalse();
        assertThat(leadOfTheTeam()).isEqualTo(sam);
        assertThat(actions()).doesNotContain("MEMBER_REMOVED");
    }

    @Test
    void aFailureToAddAnInviteeToTheTeamKeepsTheMembershipAndIsLoggedWithIdsOnly(CapturedOutput output)
            throws Exception {
        refuse("INSERT", "team_members");
        String token = insertInvite(1, "new@example.com", "MEMBER", team);

        send(new MockHttpSession(), post("/api/invites/accept"),
                body("token", token, "name", "New", "password", PASSWORD)).andExpect(status().isOk());

        long invitee = userId("new@example.com");
        assertThat(count("org_members")).isEqualTo(4);
        assertThat(output).contains("User " + invitee + " of organization 1 could not be added to team " + team)
                .doesNotContain("new@example.com");
    }

    private Long leadOfTheTeam() {
        return jdbc.queryForObject("SELECT lead_user_id FROM teams WHERE id = ?", Long.class, team);
    }

    /** Makes the database refuse the operation, to stand for any failure at that point. */
    private void refuse(String operation, String table) {
        jdbc.execute("""
                CREATE OR REPLACE FUNCTION refuse_change() RETURNS trigger LANGUAGE plpgsql AS
                $$ BEGIN RAISE EXCEPTION 'refused'; END $$""");
        jdbc.execute("CREATE TRIGGER refuse_change BEFORE " + operation + " ON " + table
                + " FOR EACH ROW EXECUTE FUNCTION refuse_change()");
    }
}
