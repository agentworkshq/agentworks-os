package dev.agentworkshq.os.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.ApiTestSupport;
import dev.agentworkshq.os.TestcontainersConfiguration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

// The complete application with the security filter chain in place.
@SpringBootTest(properties = "management.health.mail.enabled=false")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class MemberAdminApiTest extends ApiTestSupport {

    /** The administrator who signed up, and so owns the first organization. */
    private MockHttpSession owner;
    private long ownerId;

    @BeforeEach
    void firstOrganization() throws Exception {
        owner = signUp("owner@example.com", "Acme");
        ownerId = userId("owner@example.com");
    }

    @Test
    void roleChangeIsStoredLoggedAndAppliesAtOnce() throws Exception {
        long sam = addUser("sam@example.com", "MEMBER", 1);
        MockHttpSession samSession = logIn("sam@example.com");

        ResultActions changed = patchRole(owner, sam, "LEAD");

        changed.andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data.userId").value(sam))
                .andExpect(jsonPath("$.data.name").value("sam"))
                .andExpect(jsonPath("$.data.email").value("sam@example.com"))
                .andExpect(jsonPath("$.data.role").value("LEAD"))
                .andExpect(jsonPath("$.data.active").value(true));
        assertNothingInternal(changed);
        assertThat(jdbc.queryForObject("SELECT role FROM org_members WHERE user_id = ?", String.class, sam))
                .isEqualTo("LEAD");
        assertThat(jdbc.queryForMap("SELECT * FROM activity_log WHERE action = 'MEMBER_ROLE_CHANGED'"))
                .containsEntry("user_id", ownerId)
                .containsEntry("org_id", 1L)
                .containsEntry("detail", "user " + sam + ", MEMBER to LEAD");
        read(samSession, "/api/auth/me").andExpect(jsonPath("$.data.role").value("LEAD"));

        // Asking for the role the person has changes nothing and writes no entry.
        patchRole(owner, sam, "LEAD").andExpect(status().isOk());
        assertThat(actions()).containsOnlyOnce("MEMBER_ROLE_CHANGED");
    }

    @Test
    void roleChangeNeedsAKnownRole() throws Exception {
        long sam = addUser("sam@example.com", "MEMBER", 1);

        assertError(send(owner, patch("/api/members/{id}/role", sam), body("role", "BOSS")),
                400, "E006", "/api/members/" + sam + "/role");
        assertError(send(owner, patch("/api/members/{id}/role", sam), "{}"),
                400, "E005", "/api/members/" + sam + "/role")
                .andExpect(jsonPath("$.errors[0].field").value("role"));
        assertError(send(owner, patch("/api/members/{id}/status", sam), "{}"),
                400, "E005", "/api/members/" + sam + "/status")
                .andExpect(jsonPath("$.errors[0].field").value("active"));
        assertThat(jdbc.queryForObject("SELECT role FROM org_members WHERE user_id = ?", String.class, sam))
                .isEqualTo("MEMBER");
    }

    @Test
    void theOwnerStaysAnAdministrator() throws Exception {
        long second = addUser("second@example.com", "ADMIN", 1);
        MockHttpSession secondSession = logIn("second@example.com");
        List<String> before = snapshot();

        assertError(patchRole(secondSession, ownerId, "MEMBER"), 409, "E032", "/api/members/" + ownerId + "/role")
                .andExpect(jsonPath("$.message")
                        .value("The organization owner cannot be demoted, deactivated or removed"));
        assertError(patchStatus(secondSession, ownerId, false), 409, "E032", "/api/members/" + ownerId + "/status");
        assertError(removeMember(secondSession, ownerId), 409, "E032", "/api/members/" + ownerId);
        assertThat(snapshot()).isEqualTo(before);

        // Asking for the role the owner has is no demotion, and another administrator may demote themselves.
        patchRole(secondSession, ownerId, "ADMIN").andExpect(status().isOk());
        patchRole(secondSession, second, "MEMBER").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("MEMBER"));
    }

    @Test
    void theLastActiveAdministratorCannotBeDemoted() throws Exception {
        long second = addUser("second@example.com", "ADMIN", 1);
        MockHttpSession secondSession = logIn("second@example.com");
        // The owner's account is switched off, so the second administrator is the only one who can act.
        jdbc.update("UPDATE users SET is_active = FALSE WHERE id = ?", ownerId);
        List<String> before = snapshot();

        assertError(patchRole(secondSession, second, "LEAD"), 409, "E031", "/api/members/" + second + "/role")
                .andExpect(jsonPath("$.message")
                        .value("The organization must keep at least one active administrator"));

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void deactivationEndsAccessOnTheNextRequestAndReactivationRestoresIt() throws Exception {
        long sam = addUser("sam@example.com", "MEMBER", 1);
        MockHttpSession samSession = logIn("sam@example.com");
        read(samSession, "/api/products").andExpect(status().isOk());

        ResultActions deactivated = patchStatus(owner, sam, false);

        deactivated.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(sam))
                .andExpect(jsonPath("$.data.active").value(false))
                .andExpect(jsonPath("$.data.role").value("MEMBER"));
        assertNothingInternal(deactivated);
        assertThat(jdbc.queryForMap("SELECT * FROM org_members WHERE user_id = ?", sam))
                .containsEntry("is_active", false)
                .containsEntry("is_deleted", false);
        // The account itself is untouched.
        assertThat(jdbc.queryForObject("SELECT is_active FROM users WHERE id = ?", Boolean.class, sam)).isTrue();
        assertThat(jdbc.queryForMap("SELECT * FROM activity_log WHERE action = 'MEMBER_DEACTIVATED'"))
                .containsEntry("user_id", ownerId)
                .containsEntry("org_id", 1L)
                .containsEntry("detail", "user " + sam);

        // The session still exists, but the person has no organization any more.
        assertNoActiveOrganization(read(samSession, "/api/products"), "/api/products");
        assertNoActiveOrganization(read(samSession, "/api/members"), "/api/members");
        assertNoActiveOrganization(send(samSession, post("/api/products"), body("name", "X")), "/api/products");
        read(samSession, "/api/auth/me").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.id").value(sam))
                .andExpect(jsonPath("$.data.organization").value(nullValue()))
                .andExpect(jsonPath("$.data.role").value(nullValue()));
        // Logging in and out still works, and the log entry carries no organization.
        MockHttpSession again = logIn("sam@example.com");
        send(again, post("/api/auth/logout"), null).andExpect(status().isNoContent());
        assertThat(jdbc.queryForList("SELECT org_id FROM activity_log WHERE user_id = ? AND action = 'LOGOUT'",
                Long.class, sam)).containsExactly((Long) null);

        // Switching off what is off already changes nothing.
        patchStatus(owner, sam, false).andExpect(status().isOk());
        assertThat(actions()).containsOnlyOnce("MEMBER_DEACTIVATED");

        patchStatus(owner, sam, true).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));
        read(samSession, "/api/products").andExpect(status().isOk());
        read(samSession, "/api/auth/me").andExpect(jsonPath("$.data.organization.id").value(1));
        assertThat(actions()).containsOnlyOnce("MEMBER_REACTIVATED");
    }

    @Test
    void acceptingAnInviteReactivatesTheDeactivatedMembership() throws Exception {
        long sam = addUser("sam@example.com", "MEMBER", 1);
        MockHttpSession samSession = logIn("sam@example.com");
        long row = jdbc.queryForObject("SELECT id FROM org_members WHERE user_id = ?", Long.class, sam);
        patchStatus(owner, sam, false).andExpect(status().isOk());

        accept(samSession, insertInvite(1, "sam@example.com", "LEAD", null)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.organization.id").value(1))
                .andExpect(jsonPath("$.data.role").value("LEAD"));

        assertThat(jdbc.queryForList("SELECT * FROM org_members WHERE user_id = ?", sam))
                .singleElement()
                .satisfies(member -> assertThat(member)
                        .containsEntry("id", row)
                        .containsEntry("role", "LEAD")
                        .containsEntry("is_active", true)
                        .containsEntry("is_deleted", false));
        read(samSession, "/api/products").andExpect(status().isOk());
    }

    @Test
    void aPersonWhoJoinedAnotherOrganizationCannotBeReactivated() throws Exception {
        long sam = addUser("sam@example.com", "MEMBER", 1);
        MockHttpSession samSession = logIn("sam@example.com");
        patchStatus(owner, sam, false).andExpect(status().isOk());
        signUp("other@example.com", "Other");
        // Someone without an active membership may join another organization.
        accept(samSession, insertInvite(orgId("Other"), "sam@example.com", "MEMBER", null))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.organization.name").value("Other"));

        assertError(patchStatus(owner, sam, true), 409, "E030", "/api/members/" + sam + "/status")
                .andExpect(jsonPath("$.message").value("This account already belongs to another organization"));

        assertThat(jdbc.queryForObject("SELECT is_active FROM org_members WHERE org_id = 1 AND user_id = ?",
                Boolean.class, sam)).isFalse();
    }

    @Test
    void removalDeletesTheMembershipAndAPersonCanBeInvitedAgain() throws Exception {
        long sam = addUser("sam@example.com", "LEAD", 1);
        MockHttpSession samSession = logIn("sam@example.com");
        long row = jdbc.queryForObject("SELECT id FROM org_members WHERE user_id = ?", Long.class, sam);

        removeMember(owner, sam).andExpect(status().isNoContent()).andExpect(content().string(""));

        assertThat(jdbc.queryForMap("SELECT * FROM org_members WHERE user_id = ?", sam))
                .containsEntry("is_deleted", true);
        assertThat(jdbc.queryForMap("SELECT * FROM activity_log WHERE action = 'MEMBER_REMOVED'"))
                .containsEntry("user_id", ownerId)
                .containsEntry("detail", "user " + sam);
        assertNoActiveOrganization(read(samSession, "/api/products"), "/api/products");
        read(owner, "/api/members").andExpect(jsonPath("$.data[*].userId").value(contains((int) ownerId)));
        assertError(patchRole(owner, sam, "MEMBER"), 404, "E014", "/api/members/" + sam + "/role");
        assertError(removeMember(owner, sam), 404, "E014", "/api/members/" + sam);

        accept(samSession, insertInvite(1, "sam@example.com", "MEMBER", null)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("MEMBER"));

        assertThat(jdbc.queryForList("SELECT * FROM org_members WHERE user_id = ?", sam))
                .singleElement()
                .satisfies(member -> assertThat(member)
                        .containsEntry("id", row)
                        .containsEntry("role", "MEMBER")
                        .containsEntry("is_active", true)
                        .containsEntry("is_deleted", false));
        read(samSession, "/api/products").andExpect(status().isOk());
    }

    @Test
    void anAdministratorCannotDeactivateOrRemoveThemselves() throws Exception {
        long second = addUser("second@example.com", "ADMIN", 1);
        MockHttpSession secondSession = logIn("second@example.com");
        List<String> before = snapshot();

        assertError(removeMember(secondSession, second), 409, "E033", "/api/members/" + second)
                .andExpect(jsonPath("$.message").value("You cannot deactivate or remove yourself"));
        assertError(patchStatus(secondSession, second, false), 409, "E033", "/api/members/" + second + "/status");
        // The owner is told the same: the rule about oneself comes first.
        assertError(removeMember(owner, ownerId), 409, "E033", "/api/members/" + ownerId);
        assertError(patchStatus(owner, ownerId, false), 409, "E033", "/api/members/" + ownerId + "/status");

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void membersAndLeadsCannotChangeAnything() throws Exception {
        long member = addUser("member@example.com", "MEMBER", 1);
        long lead = addUser("lead@example.com", "LEAD", 1);
        MockHttpSession memberSession = logIn("member@example.com");
        MockHttpSession leadSession = logIn("lead@example.com");
        List<String> before = snapshot();

        for (MockHttpSession caller : List.of(memberSession, leadSession)) {
            assertForbidden(patchRole(caller, member, "ADMIN"), "/api/members/" + member + "/role");
            assertForbidden(patchRole(caller, lead, "MEMBER"), "/api/members/" + lead + "/role");
            assertForbidden(patchStatus(caller, member, false), "/api/members/" + member + "/status");
            assertForbidden(removeMember(caller, lead), "/api/members/" + lead);
            assertForbidden(read(caller, "/api/activity"), "/api/activity");
        }

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void everyoneOfTheOrganizationIsListedWithTheirStatus() throws Exception {
        long sam = addUser("sam@example.com", "MEMBER", 1);
        addUser("kim@example.com", "LEAD", 1);
        long gone = addUser("gone@example.com", "MEMBER", 1);
        patchStatus(owner, sam, false).andExpect(status().isOk());
        removeMember(owner, gone).andExpect(status().isNoContent());
        signUp("other@example.com", "Other");

        ResultActions list = read(logIn("kim@example.com"), "/api/members");

        list.andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].name").value(contains("kim", "owner", "sam")))
                .andExpect(jsonPath("$.data[*].active").value(contains(true, true, false)))
                .andExpect(jsonPath("$.data[*].role").value(contains("LEAD", "ADMIN", "MEMBER")))
                .andExpect(jsonPath("$.data[0].userId").isNumber())
                .andExpect(jsonPath("$.data[0].id").doesNotExist())
                .andExpect(jsonPath("$.metadata.totalItems").value(3));
        assertNothingInternal(list);
    }

    @Test
    void anotherOrganizationsPeopleAreNotFound() throws Exception {
        long sam = addUser("sam@example.com", "MEMBER", 1);
        MockHttpSession otherAdmin = signUp("other@example.com", "Other");
        List<String> before = snapshot();

        assertError(patchRole(otherAdmin, sam, "ADMIN"), 404, "E014", "/api/members/" + sam + "/role");
        assertError(patchStatus(otherAdmin, sam, false), 404, "E014", "/api/members/" + sam + "/status");
        assertError(removeMember(otherAdmin, sam), 404, "E014", "/api/members/" + sam);
        assertError(patchRole(otherAdmin, 9999, "ADMIN"), 404, "E014", "/api/members/9999/role");

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void aPersonWithoutAnActiveMembershipCanLogInButReachesNothingOfAnOrganization() throws Exception {
        addUserWithoutOrganization("loner@example.com");

        MockHttpSession loner = new MockHttpSession();
        send(loner, post("/api/auth/login"), body("email", "loner@example.com", "password", PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.email").value("loner@example.com"))
                .andExpect(jsonPath("$.data.organization").value(nullValue()))
                .andExpect(jsonPath("$.data.role").value(nullValue()));
        read(loner, "/api/auth/me").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.organization").value(nullValue()));

        for (String path : List.of("/api/products", "/api/products/1", "/api/teams/1", "/api/members",
                "/api/invites", "/api/activity", "/api/dashboard/summary")) {
            assertNoActiveOrganization(read(loner, path), path);
        }
        assertNoActiveOrganization(send(loner, post("/api/products"), body("name", "X")), "/api/products");
        assertNoActiveOrganization(patchRole(loner, ownerId, "MEMBER"), "/api/members/" + ownerId + "/role");
        assertNoActiveOrganization(removeMember(loner, ownerId), "/api/members/" + ownerId);
        send(loner, post("/api/auth/logout"), null).andExpect(status().isNoContent());
    }

    @Test
    void aPersonBelongsToOneOrganizationAtATime() throws Exception {
        MockHttpSession otherAdmin = signUp("other@example.com", "Other");
        String token = insertInvite(1, "other@example.com", "MEMBER", null);
        String newcomer = insertInvite(1, "new@example.com", "MEMBER", null);

        mockMvc.perform(get("/api/invites/info").param("token", token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userExists").value(true))
                .andExpect(jsonPath("$.data.hasActiveOrganization").value(true));
        mockMvc.perform(get("/api/invites/info").param("token", newcomer)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userExists").value(false))
                .andExpect(jsonPath("$.data.hasActiveOrganization").value(false));
        assertError(accept(otherAdmin, token), 409, "E030", "/api/invites/accept");

        assertThat(count("org_members")).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT status FROM invites WHERE email = 'other@example.com'",
                String.class)).isEqualTo("PENDING");
        // The database refuses a second active membership too, whichever way it is written.
        assertThatThrownBy(() -> addUserMembership(userId("other@example.com")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void activityListsTheNewActionsNewestFirstWithTheNameOfWhoActed() throws Exception {
        long sam = addUser("sam@example.com", "MEMBER", 1);
        patchRole(owner, sam, "LEAD").andExpect(status().isOk());
        patchStatus(owner, sam, false).andExpect(status().isOk());
        patchStatus(owner, sam, true).andExpect(status().isOk());
        removeMember(owner, sam).andExpect(status().isNoContent());

        ResultActions list = read(owner, "/api/activity?size=100");

        list.andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data[*].action").value(contains("MEMBER_REMOVED", "MEMBER_REACTIVATED",
                        "MEMBER_DEACTIVATED", "MEMBER_ROLE_CHANGED", "LOGIN_SUCCESS", "SIGNUP")))
                .andExpect(jsonPath("$.data[0].detail").value("user " + sam))
                .andExpect(jsonPath("$.data[3].detail").value("user " + sam + ", MEMBER to LEAD"))
                .andExpect(jsonPath("$.data[0].userName").value("owner"))
                .andExpect(jsonPath("$.data[0].id").isNumber())
                .andExpect(jsonPath("$.data[0].createdOn").isNotEmpty())
                .andExpect(jsonPath("$.metadata.totalItems").value(6));
        assertThat(jsonMapper.readTree(list.andReturn().getResponse().getContentAsString())
                .path("data").get(0).propertyNames()).containsExactlyInAnyOrder("id", "createdOn", "action",
                "detail", "userName");
        assertNothingInternal(list);
    }

    @Test
    void activityIsPagedNewestFirstAndHoldsNoPersonalData() throws Exception {
        for (int i = 0; i < 25; i++) {
            jdbc.update("""
                    INSERT INTO activity_log (created_on, updated_on, is_active, is_deleted, user_id, org_id, action,
                                              detail)
                    VALUES (now() + CAST(? AS INTERVAL), now(), TRUE, FALSE, ?, 1, 'PRODUCT_CREATED', ?)""",
                    (i + 1) + " seconds", ownerId, "entry " + i);
        }

        read(owner, "/api/activity").andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(10)))
                .andExpect(jsonPath("$.data[0].detail").value("entry 24"))
                .andExpect(jsonPath("$.data[9].detail").value("entry 15"))
                .andExpect(jsonPath("$.metadata.currentPage").value(0))
                .andExpect(jsonPath("$.metadata.pageSize").value(10))
                .andExpect(jsonPath("$.metadata.totalPages").value(3))
                .andExpect(jsonPath("$.metadata.totalItems").value(27));
        read(owner, "/api/activity?page=2&size=10").andExpect(jsonPath("$.data", hasSize(7)))
                .andExpect(jsonPath("$.data[0].detail").value("entry 4"))
                .andExpect(jsonPath("$.data[6].action").value("SIGNUP"));
        read(owner, "/api/activity?page=1&size=5").andExpect(jsonPath("$.data[0].detail").value("entry 19"));
        assertError(read(owner, "/api/activity?size=101"), 400, "E019", "/api/activity");
        assertError(read(owner, "/api/activity?size=0"), 400, "E019", "/api/activity");
        assertError(read(owner, "/api/activity?page=-1"), 400, "E018", "/api/activity");
        assertError(mockMvc.perform(get("/api/activity")), 401, "E003", "/api/activity");

        // Nothing written by the new actions carries an address or a secret.
        long sam = addUser("sam@example.com", "MEMBER", 1);
        patchRole(owner, sam, "LEAD").andExpect(status().isOk());
        patchStatus(owner, sam, false).andExpect(status().isOk());
        removeMember(owner, sam).andExpect(status().isNoContent());
        assertThat(jdbc.queryForList("SELECT detail FROM activity_log WHERE action LIKE 'MEMBER%'", String.class))
                .hasSize(3).allSatisfy(detail -> assertThat(detail).doesNotContain("@", "sam", PASSWORD));
    }

    @Test
    void activityOfAnotherOrganizationNeverAppears() throws Exception {
        MockHttpSession otherAdmin = signUp("other@example.com", "Other");
        long colleague = addUser("colleague@example.com", "MEMBER", orgId("Other"));
        patchRole(otherAdmin, colleague, "LEAD").andExpect(status().isOk());
        long sam = addUser("sam@example.com", "MEMBER", 1);
        patchRole(owner, sam, "LEAD").andExpect(status().isOk());

        read(owner, "/api/activity?size=100").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].userName").value(contains("owner", "owner", "owner")))
                .andExpect(jsonPath("$.data[0].detail").value("user " + sam + ", MEMBER to LEAD"))
                .andExpect(jsonPath("$.metadata.totalItems").value(3));
        read(otherAdmin, "/api/activity?size=100").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].userName").value(contains("other", "other", "other")))
                .andExpect(jsonPath("$.metadata.totalItems").value(3));
    }

    @Test
    void everyNewEndpointIsDocumentedWithExamples() throws Exception {
        ResultActions docs = mockMvc.perform(get("/api/v3/api-docs")).andExpect(status().isOk());

        Map<String, List<String>> successes = Map.of(
                "/api/members/{userId}/role", List.of("patch:200"),
                "/api/members/{userId}/status", List.of("patch:200"),
                "/api/members/{userId}/team", List.of("put:200"),
                "/api/activity", List.of("get:200"),
                "/api/dashboard/summary", List.of("get:200"));
        for (var path : successes.entrySet()) {
            for (String operation : path.getValue()) {
                String[] parts = operation.split(":");
                docs.andExpect(jsonPath("$.paths['" + path.getKey() + "']." + parts[0] + ".responses['" + parts[1]
                        + "'].content['application/json'].examples").isNotEmpty());
            }
        }
        for (String errorCode : List.of("400", "401", "403", "404", "409")) {
            docs.andExpect(jsonPath("$.paths['/api/members/{userId}/status'].patch.responses['" + errorCode
                    + "'].content['application/json'].examples").isNotEmpty());
        }
        docs.andExpect(jsonPath("$.paths['/api/members/{userId}'].delete.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/members/{userId}'].delete.responses['200']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/activity'].get.responses['403'].content['application/json']"
                        + ".examples.noOrganization").exists());
    }

    private void addUserMembership(long userId) {
        jdbc.update("""
                INSERT INTO org_members (created_on, updated_on, is_active, is_deleted, org_id, user_id, role)
                VALUES (now(), now(), TRUE, FALSE, 1, ?, 'MEMBER')""", userId);
    }

    private ResultActions patchRole(MockHttpSession session, long userId, String role) throws Exception {
        return send(session, patch("/api/members/{id}/role", userId), body("role", role));
    }

    private ResultActions patchStatus(MockHttpSession session, long userId, boolean active) throws Exception {
        return send(session, patch("/api/members/{id}/status", userId), body("active", active));
    }

    private ResultActions removeMember(MockHttpSession session, long userId) throws Exception {
        return send(session, delete("/api/members/{id}", userId), null);
    }
}
