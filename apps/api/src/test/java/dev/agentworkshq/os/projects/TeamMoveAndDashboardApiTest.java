package dev.agentworkshq.os.projects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.ApiTestSupport;
import dev.agentworkshq.os.TestcontainersConfiguration;
import java.util.List;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

// The complete application with the security filter chain in place.
@SpringBootTest(properties = "management.health.mail.enabled=false")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TeamMoveAndDashboardApiTest extends ApiTestSupport {

    private MockHttpSession admin;
    private long adminId;
    private long first;
    private long second;
    private long sam;

    @BeforeEach
    void organizationWithTwoTeams() throws Exception {
        admin = signUp("admin@example.com", "Acme");
        adminId = userId("admin@example.com");
        long product = createdId(send(admin, post("/api/products"), body("name", "Mobile App")));
        first = createdId(send(admin, post("/api/products/{id}/teams", product), body("name", "First")));
        second = createdId(send(admin, post("/api/products/{id}/teams", product), body("name", "Second")));
        sam = addUser("sam@example.com", "MEMBER", 1);
    }

    @Test
    void aMemberMovesFromOneTeamToAnotherInOneStep() throws Exception {
        addToTeam(first, sam);

        ResultActions moved = move(admin, sam, second, first);

        moved.andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data.teamId").value(second))
                .andExpect(jsonPath("$.data.userId").value(sam))
                .andExpect(jsonPath("$.data.userName").value("sam"))
                .andExpect(jsonPath("$.data.userEmail").value("sam@example.com"))
                .andExpect(jsonPath("$.data.role").value("MEMBER"));
        assertNothingInternal(moved);
        assertThat(memberships()).containsExactly(tuple(first, sam, true), tuple(second, sam, false));
        assertThat(jdbc.queryForMap("SELECT * FROM activity_log WHERE action = 'MEMBER_MOVED'"))
                .containsEntry("user_id", adminId)
                .containsEntry("org_id", 1L)
                .containsEntry("detail", "user " + sam + ", from team " + first + ", to team " + second);
    }

    @Test
    void withoutASourceTeamThePersonIsOnlyAdded() throws Exception {
        addToTeam(first, sam);

        move(admin, sam, second, null).andExpect(status().isOk());

        assertThat(memberships()).containsExactly(tuple(first, sam, false), tuple(second, sam, false));
        assertThat(jdbc.queryForObject("SELECT detail FROM activity_log WHERE action = 'MEMBER_MOVED'",
                String.class)).isEqualTo("user " + sam + ", to team " + second);
    }

    @Test
    void aRemovedMembershipOfTheTargetTeamIsBroughtBack() throws Exception {
        addToTeam(first, sam);
        long oldRow = addToTeam(second, sam);
        jdbc.update("UPDATE team_members SET is_deleted = TRUE, role = 'LEAD' WHERE id = ?", oldRow);

        move(admin, sam, second, first).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(oldRow))
                .andExpect(jsonPath("$.data.role").value("MEMBER"));

        assertThat(jdbc.queryForList("SELECT id, role, is_deleted FROM team_members WHERE team_id = ?", second))
                .singleElement()
                .satisfies(row -> assertThat(row)
                        .containsEntry("id", oldRow)
                        .containsEntry("role", "MEMBER")
                        .containsEntry("is_deleted", false));
        assertThat(memberships()).contains(tuple(first, sam, true));
    }

    @Test
    void aMoveThatCannotBeFinishedChangesNothing() throws Exception {
        addToTeam(first, sam);
        addToTeam(second, sam);
        long kim = addUser("kim@example.com", "MEMBER", 1);
        MockHttpSession otherAdmin = signUp("other@example.com", "Other");
        long foreignProduct = createdId(send(otherAdmin, post("/api/products"), body("name", "Theirs")));
        long foreignTeam = createdId(send(otherAdmin, post("/api/products/{id}/teams", foreignProduct),
                body("name", "Foreign")));
        long theirPerson = addUser("their@example.com", "MEMBER", orgId("Other"));
        long inactive = addUser("inactive@example.com", "MEMBER", 1);
        jdbc.update("UPDATE org_members SET is_active = FALSE WHERE user_id = ?", inactive);
        String path = "/api/members/" + sam + "/team";
        List<String> before = snapshot();

        // Already on the target team: the source membership is not removed either.
        assertError(move(admin, sam, second, first), 409, "E017", path);
        // Not on the source team.
        assertError(move(admin, kim, second, first), 404, "E015", "/api/members/" + kim + "/team");
        // Teams of another organization, as target or as source.
        assertError(move(admin, sam, foreignTeam, null), 404, "E013", path);
        assertError(move(admin, sam, first, foreignTeam), 404, "E013", path);
        assertError(move(admin, sam, 9999, null), 404, "E013", path);
        assertError(move(admin, sam, first, 9999L), 404, "E013", path);
        // People of another organization, people who are not active members and people who do not exist.
        assertError(move(admin, theirPerson, first, null), 404, "E014", "/api/members/" + theirPerson + "/team");
        assertError(move(admin, inactive, first, null), 404, "E014", "/api/members/" + inactive + "/team");
        assertError(move(admin, 9999, first, null), 404, "E014", "/api/members/9999/team");
        // The other organization's administrator cannot reach this one.
        assertError(move(otherAdmin, sam, foreignTeam, null), 404, "E014", path);
        assertError(send(admin, put("/api/members/{id}/team", sam), "{}"), 400, "E005", path)
                .andExpect(jsonPath("$.errors[0].field").value("toTeamId"));

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void membersAndLeadsCannotMovePeople() throws Exception {
        addToTeam(first, sam);
        long lead = addUser("lead@example.com", "LEAD", 1);
        jdbc.update("UPDATE teams SET lead_user_id = ? WHERE id = ?", lead, first);
        List<MockHttpSession> callers = List.of(logIn("sam@example.com"), logIn("lead@example.com"));
        List<String> before = snapshot();

        for (MockHttpSession caller : callers) {
            assertForbidden(move(caller, sam, second, first), "/api/members/" + sam + "/team");
        }

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void removingSomeoneFromTheOrganizationTakesThemOffItsTeamsAndALaterInviteBringsThemBack() throws Exception {
        MockHttpSession samSession = logIn("sam@example.com");
        long kim = addUser("kim@example.com", "MEMBER", 1);
        addToTeam(first, sam);
        addToTeam(second, sam);
        addToTeam(first, kim);
        MockHttpSession otherAdmin = signUp("other@example.com", "Other");
        long foreignProduct = createdId(send(otherAdmin, post("/api/products"), body("name", "Theirs")));
        long foreignTeam = createdId(send(otherAdmin, post("/api/products/{id}/teams", foreignProduct),
                body("name", "Foreign")));
        addToTeam(foreignTeam, userId("other@example.com"));

        send(admin, delete("/api/members/{id}", sam), null).andExpect(status().isNoContent());

        // Done by the projects module, which hears about the removal after it has been committed.
        assertThat(memberships()).containsExactly(tuple(first, sam, true), tuple(second, sam, true),
                tuple(first, kim, false), tuple(foreignTeam, userId("other@example.com"), false));
        read(admin, "/api/teams/" + first + "/members").andExpect(jsonPath("$.metadata.totalItems").value(1))
                .andExpect(jsonPath("$.data[0].userId").value(kim));

        accept(samSession, insertInvite(1, "sam@example.com", "MEMBER", second)).andExpect(status().isOk());

        // The person is back in the organization and on the team of the new invite only.
        assertThat(memberships()).contains(tuple(first, sam, true), tuple(second, sam, false));
        read(samSession, "/api/teams/" + second + "/members").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].userId").value(sam));
    }

    @Test
    void deactivatingSomeoneKeepsTheirTeamMemberships() throws Exception {
        addToTeam(first, sam);
        MockHttpSession samSession = logIn("sam@example.com");

        send(admin, patch("/api/members/{id}/status", sam), body("active", false)).andExpect(status().isOk());

        assertThat(memberships()).containsExactly(tuple(first, sam, false));
        assertNoActiveOrganization(read(samSession, "/api/teams/" + first), "/api/teams/" + first);

        send(admin, patch("/api/members/{id}/status", sam), body("active", true)).andExpect(status().isOk());

        read(samSession, "/api/teams/" + first + "/members").andExpect(jsonPath("$.data[0].userId").value(sam));
    }

    @Test
    void theSummaryCountsWhatBelongsToTheOrganizationOnly() throws Exception {
        // Two products and three teams, and one of each that was deleted.
        long web = createdId(send(admin, post("/api/products"), body("name", "Web App")));
        createdId(send(admin, post("/api/products/{id}/teams", web), body("name", "Third")));
        long deletedProduct = createdId(send(admin, post("/api/products"), body("name", "Gone")));
        long deletedTeam = createdId(send(admin, post("/api/products/{id}/teams", deletedProduct),
                body("name", "Gone team")));
        send(admin, delete("/api/teams/{id}", deletedTeam), null).andExpect(status().isNoContent());
        send(admin, delete("/api/products/{id}", deletedProduct), null).andExpect(status().isNoContent());
        // Members: the administrator and sam count, a switched-off membership and account do not.
        long off = addUser("off@example.com", "MEMBER", 1);
        long locked = addUser("locked@example.com", "MEMBER", 1);
        jdbc.update("UPDATE org_members SET is_active = FALSE WHERE user_id = ?", off);
        jdbc.update("UPDATE users SET is_active = FALSE WHERE id = ?", locked);
        // Invites: one waits, the others were answered, withdrawn or have run out.
        insertInvite(1, "waiting@example.com", "MEMBER", null);
        insertInvite(1, "accepted@example.com", "MEMBER", null, "ACCEPTED", "7 days");
        insertInvite(1, "revoked@example.com", "MEMBER", null, "REVOKED", "7 days");
        insertInvite(1, "expired@example.com", "MEMBER", null, "EXPIRED", "-1 day");
        insertInvite(1, "late@example.com", "MEMBER", null, "PENDING", "-1 minute");
        // A second organization with numbers of its own.
        MockHttpSession otherAdmin = signUp("other@example.com", "Other");
        createdId(send(otherAdmin, post("/api/products"), body("name", "Theirs")));
        insertInvite(orgId("Other"), "x@example.com", "MEMBER", null);
        insertInvite(orgId("Other"), "y@example.com", "MEMBER", null);

        for (MockHttpSession caller : List.of(admin, logIn("sam@example.com"))) {
            ResultActions summary = read(caller, "/api/dashboard/summary");

            summary.andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("success"))
                    .andExpect(jsonPath("$.data.products").value(2))
                    .andExpect(jsonPath("$.data.teams").value(3))
                    .andExpect(jsonPath("$.data.activeMembers").value(2))
                    .andExpect(jsonPath("$.data.pendingInvites").value(1));
            assertNothingInternal(summary);
        }
        read(otherAdmin, "/api/dashboard/summary").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.products").value(1))
                .andExpect(jsonPath("$.data.teams").value(0))
                .andExpect(jsonPath("$.data.activeMembers").value(1))
                .andExpect(jsonPath("$.data.pendingInvites").value(2));
    }

    @Test
    void theSummaryCountsOpenOverdueAndOwnTasksOfTheOrganizationOnly() throws Exception {
        MockHttpSession otherAdmin = signUp("other@example.com", "Other");
        long otherProduct = createdId(send(otherAdmin, post("/api/products"), body("name", "Elsewhere")));
        long otherUser = userId("other@example.com");
        String yesterday = "((now() AT TIME ZONE 'UTC')::date - 1)";
        String today = "(now() AT TIME ZONE 'UTC')::date";
        // Open and overdue, assigned to sam.
        insertTask(1, "TODO", yesterday, sam, false);
        // Open without a due date, assigned to the administrator.
        insertTask(1, "IN_REVIEW", null, adminId, false);
        // Open and due today, so not overdue yet, assigned to sam.
        insertTask(1, "IN_PROGRESS", today, sam, false);
        // Done, however late, counts nowhere.
        insertTask(1, "DONE", yesterday, sam, false);
        // Deleted tasks count nowhere.
        insertTask(1, "TODO", yesterday, sam, true);
        // Another organization's task is overdue and open for that organization only.
        insertTask(otherProduct, "TODO", yesterday, otherUser, false);

        ResultActions adminSummary = read(admin, "/api/dashboard/summary");
        adminSummary.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.openTasks").value(3))
                .andExpect(jsonPath("$.data.overdueTasks").value(1))
                .andExpect(jsonPath("$.data.myOpenTasks").value(1));
        assertNothingInternal(adminSummary);
        read(logIn("sam@example.com"), "/api/dashboard/summary")
                .andExpect(jsonPath("$.data.openTasks").value(3))
                .andExpect(jsonPath("$.data.overdueTasks").value(1))
                .andExpect(jsonPath("$.data.myOpenTasks").value(2));
        read(otherAdmin, "/api/dashboard/summary")
                .andExpect(jsonPath("$.data.openTasks").value(1))
                .andExpect(jsonPath("$.data.overdueTasks").value(1))
                .andExpect(jsonPath("$.data.myOpenTasks").value(1));
    }

    @Test
    void anOrganizationWithoutTasksHasZeroTaskCounts() throws Exception {
        read(admin, "/api/dashboard/summary")
                .andExpect(jsonPath("$.data.openTasks").value(0))
                .andExpect(jsonPath("$.data.overdueTasks").value(0))
                .andExpect(jsonPath("$.data.myOpenTasks").value(0))
                .andExpect(jsonPath("$.data.activeGoals").value(0))
                .andExpect(jsonPath("$.data.atRiskGoals").value(0));
    }

    /** The due date is an SQL expression, or null for none. */
    private void insertTask(long productId, String status, String dueDate, long assignee, boolean deleted) {
        jdbc.update("""
                INSERT INTO tasks (created_on, updated_on, is_active, is_deleted, product_id, title, status,
                                   priority, assignee_user_id, reporter_user_id, due_date, position)
                SELECT now(), now(), TRUE, ?, ?, 'Task', ?, 'LOW', ?, ?, %s, 0""".formatted(dueDate == null ? "NULL" : dueDate),
                deleted, productId, status, assignee, assignee);
    }

    @Test
    void theSummaryNeedsALoginAndAnOrganization() throws Exception {
        addUserWithoutOrganization("loner@example.com");

        assertError(mockMvc.perform(get("/api/dashboard/summary")), 401, "E003", "/api/dashboard/summary");
        assertNoActiveOrganization(read(logIn("loner@example.com"), "/api/dashboard/summary"),
                "/api/dashboard/summary");
    }

    private long createdId(ResultActions result) throws Exception {
        String json = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return jsonMapper.readTree(json).path("data").path("id").asLong();
    }

    private ResultActions move(MockHttpSession session, long userId, long toTeamId, Long fromTeamId)
            throws Exception {
        return send(session, put("/api/members/{id}/team", userId), body("toTeamId", toTeamId,
                "fromTeamId", fromTeamId));
    }

    /** Puts the person on the team straight in the database and returns the id of the row. */
    private long addToTeam(long teamId, long userId) {
        return jdbc.queryForObject("""
                INSERT INTO team_members (created_on, updated_on, is_active, is_deleted, team_id, user_id, role)
                VALUES (now(), now(), TRUE, FALSE, ?, ?, 'MEMBER') RETURNING id""", Long.class, teamId, userId);
    }

    /** Team, person and whether the row is marked as deleted, in the order the rows were created. */
    private List<Tuple> memberships() {
        return jdbc.queryForList("SELECT team_id, user_id, is_deleted FROM team_members ORDER BY id").stream()
                .map(row -> tuple(row.get("team_id"), row.get("user_id"), row.get("is_deleted")))
                .toList();
    }
}
