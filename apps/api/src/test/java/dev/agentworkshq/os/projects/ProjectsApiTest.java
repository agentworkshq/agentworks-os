package dev.agentworkshq.os.projects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.TestcontainersConfiguration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.json.JsonMapper;

// The complete application with the security filter chain in place.
@SpringBootTest(properties = "management.health.mail.enabled=false")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ProjectsApiTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JsonMapper jsonMapper;

    /** Administrator of the first organization. */
    private MockHttpSession admin;
    private long adminId;

    @BeforeEach
    void freshOrganization() throws Exception {
        jdbc.execute("TRUNCATE team_members, teams, products, activity_log, org_members, organizations, users "
                + "RESTART IDENTITY CASCADE");
        admin = signUp("admin@example.com", "Acme");
        adminId = userId("admin@example.com");
    }

    @Test
    void adminCreatesReadsUpdatesAndDeletesAProduct() throws Exception {
        ResultActions created = send(admin, post("/api/products"),
                body("name", "  Mobile App  ", "description", "Phones"));

        created.andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/products/1"))
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.name").value("Mobile App"))
                .andExpect(jsonPath("$.data.description").value("Phones"))
                .andExpect(jsonPath("$.data.createdOn").isNotEmpty())
                .andExpect(jsonPath("$.data.updatedOn").isNotEmpty());
        assertNothingInternal(created);

        read(admin, "/api/products/1").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Mobile App"));

        send(admin, put("/api/products/1"), body("name", "Web App", "description", " "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Web App"))
                .andExpect(jsonPath("$.data.description").value(nullValue()));
        assertThat(jdbc.queryForObject("SELECT updated_on > created_on FROM products", Boolean.class)).isTrue();

        send(admin, delete("/api/products/1"), null)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        assertThat(jdbc.queryForMap("SELECT * FROM products"))
                .containsEntry("org_id", 1L)
                .containsEntry("is_deleted", true);
        assertThat(projectActions())
                .containsExactly("PRODUCT_CREATED", "PRODUCT_UPDATED", "PRODUCT_DELETED");
    }

    @Test
    void adminCreatesReadsUpdatesAndDeletesATeam() throws Exception {
        long product = createProduct(admin, "Mobile App");
        long lead = addUser("lead@example.com", "LEAD", 1);

        ResultActions created = send(admin, post("/api/products/{id}/teams", product),
                body("name", "Core", "description", "Basics", "leadUserId", lead));

        created.andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/teams/1"))
                .andExpect(jsonPath("$.data.productId").value(product))
                .andExpect(jsonPath("$.data.name").value("Core"))
                .andExpect(jsonPath("$.data.leadUserId").value(lead));
        assertNothingInternal(created);

        read(admin, "/api/teams/1").andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value("Core"));
        read(admin, "/api/products/1/teams").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].name").value(contains("Core")));

        send(admin, put("/api/teams/1"), body("name", "Platform"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Platform"))
                .andExpect(jsonPath("$.data.description").value(nullValue()))
                .andExpect(jsonPath("$.data.leadUserId").value(nullValue()));

        send(admin, delete("/api/teams/1"), null).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT is_deleted FROM teams", Boolean.class)).isTrue();
        assertThat(projectActions())
                .containsExactly("PRODUCT_CREATED", "TEAM_CREATED", "TEAM_UPDATED", "TEAM_DELETED");
    }

    @Test
    void adminAddsListsAndRemovesMembersAndCanAddThemAgain() throws Exception {
        long team = createTeam(admin, createProduct(admin, "Mobile App"), "Core", null);
        long member = addUser("member@example.com", "MEMBER", 1);

        ResultActions added = addMember(admin, team, member);

        added.andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/teams/1/members"))
                .andExpect(jsonPath("$.data.teamId").value(team))
                .andExpect(jsonPath("$.data.userId").value(member))
                .andExpect(jsonPath("$.data.role").value("MEMBER"));
        assertNothingInternal(added);
        assertError(addMember(admin, team, member), 409, "E017", "/api/teams/1/members");

        read(admin, "/api/teams/1/members").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].userId").value(contains((int) member)));

        removeMember(admin, team, member).andExpect(status().isNoContent());
        read(admin, "/api/teams/1/members").andExpect(jsonPath("$.data").value(empty()))
                .andExpect(jsonPath("$.metadata.totalItems").value(0));
        assertError(removeMember(admin, team, member), 404, "E015", "/api/teams/1/members");

        send(admin, post("/api/teams/{id}/members", team), body("userId", member, "role", "LEAD"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.role").value("LEAD"));
        assertThat(jdbc.queryForList("SELECT user_id, role, is_deleted FROM team_members"))
                .extracting(row -> row.get("user_id"), row -> row.get("role"), row -> row.get("is_deleted"))
                .containsExactly(tuple(member, "LEAD", false));
        assertThat(projectActions()).containsExactly("PRODUCT_CREATED", "TEAM_CREATED",
                "TEAM_MEMBER_ADDED", "TEAM_MEMBER_REMOVED", "TEAM_MEMBER_ADDED");
    }

    @Test
    void teamMembersCarryNameAndEmailUntilThePersonLeaves() throws Exception {
        long team = createTeam(admin, createProduct(admin, "Mobile App"), "Core", null);
        long member = addUser("member@example.com", "MEMBER", 1);

        addMember(admin, team, member).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.userName").value("Colleague"))
                .andExpect(jsonPath("$.data.userEmail").value("member@example.com"));
        read(admin, "/api/teams/1/members")
                .andExpect(jsonPath("$.data[0].userName").value("Colleague"))
                .andExpect(jsonPath("$.data[0].userEmail").value("member@example.com"));

        jdbc.update("UPDATE users SET is_active = FALSE WHERE id = ?", member);

        read(admin, "/api/teams/1/members").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].userId").value(member))
                .andExpect(jsonPath("$.data[0].userName").value(nullValue()))
                .andExpect(jsonPath("$.data[0].userEmail").value(nullValue()));
    }

    @Test
    void activityEntriesNameTheCallerAndOrganizationAndOnlyIdentifiers() throws Exception {
        long team = createTeam(admin, createProduct(admin, "Secret Plans"), "Hidden", null);
        addMember(admin, team, adminId).andExpect(status().isCreated());

        assertThat(jdbc.queryForList("SELECT * FROM activity_log WHERE action = 'TEAM_MEMBER_ADDED'"))
                .singleElement()
                .satisfies(entry -> assertThat(entry)
                        .containsEntry("user_id", adminId)
                        .containsEntry("org_id", 1L)
                        .containsEntry("detail", "team 1, user 1"));
    }

    @Test
    void memberReadsEverythingButEveryWriteIsForbidden() throws Exception {
        long product = createProduct(admin, "Mobile App");
        long team = createTeam(admin, product, "Core", null);
        addMember(admin, team, adminId).andExpect(status().isCreated());
        long memberId = addUser("member@example.com", "MEMBER", 1);
        MockHttpSession member = logIn("member@example.com");
        List<String> before = snapshot();

        for (String path : List.of("/api/products", "/api/products/1", "/api/products/1/teams", "/api/teams/1",
                "/api/teams/1/members")) {
            read(member, path).andExpect(status().isOk());
        }

        assertForbidden(send(member, post("/api/products"), body("name", "X")), "/api/products");
        assertForbidden(send(member, put("/api/products/1"), body("name", "X")), "/api/products/1");
        assertForbidden(send(member, delete("/api/products/1"), null), "/api/products/1");
        assertForbidden(send(member, post("/api/products/1/teams"), body("name", "X")), "/api/products/1/teams");
        assertForbidden(send(member, put("/api/teams/1"), body("name", "X")), "/api/teams/1");
        assertForbidden(send(member, delete("/api/teams/1"), null), "/api/teams/1");
        assertForbidden(addMember(member, team, memberId), "/api/teams/1/members");
        assertForbidden(removeMember(member, team, adminId), "/api/teams/1/members");

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void leadManagesMembersOnlyOfTeamsTheyLead() throws Exception {
        long product = createProduct(admin, "Mobile App");
        long leadId = addUser("lead@example.com", "LEAD", 1);
        long memberId = addUser("member@example.com", "MEMBER", 1);
        long own = createTeam(admin, product, "Own", leadId);
        long other = createTeam(admin, product, "Other", null);
        addMember(admin, other, memberId).andExpect(status().isCreated());
        MockHttpSession lead = logIn("lead@example.com");

        addMember(lead, own, memberId).andExpect(status().isCreated());
        removeMember(lead, own, memberId).andExpect(status().isNoContent());

        List<String> before = snapshot();
        assertForbidden(addMember(lead, other, leadId), "/api/teams/2/members");
        assertForbidden(removeMember(lead, other, memberId), "/api/teams/2/members");
        assertForbidden(send(lead, post("/api/products"), body("name", "X")), "/api/products");
        assertForbidden(send(lead, put("/api/products/1"), body("name", "X")), "/api/products/1");
        assertForbidden(send(lead, delete("/api/products/1"), null), "/api/products/1");
        assertForbidden(send(lead, post("/api/products/1/teams"), body("name", "X")), "/api/products/1/teams");
        assertForbidden(send(lead, put("/api/teams/1"), body("name", "X")), "/api/teams/1");
        assertForbidden(send(lead, delete("/api/teams/1"), null), "/api/teams/1");
        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void beingNamedAsLeadGivesAnOrdinaryMemberNoRights() throws Exception {
        long product = createProduct(admin, "Mobile App");
        long memberId = addUser("member@example.com", "MEMBER", 1);
        long team = createTeam(admin, product, "Core", memberId);

        assertForbidden(addMember(logIn("member@example.com"), team, memberId), "/api/teams/1/members");
    }

    @Test
    void anotherOrganizationSeesAndChangesNothing() throws Exception {
        long product = createProduct(admin, "Mobile App");
        long team = createTeam(admin, product, "Core", null);
        addMember(admin, team, adminId).andExpect(status().isCreated());
        MockHttpSession outsiderAdmin = signUp("other@example.com", "Other Org");
        addUser("outsider@example.com", "MEMBER", 2);
        MockHttpSession outsiderMember = logIn("outsider@example.com");
        List<String> before = snapshot();

        // Even a caller without any write rights learns only that there is nothing there.
        for (MockHttpSession caller : List.of(outsiderAdmin, outsiderMember)) {
            read(caller, "/api/products").andExpect(status().isOk())
                    .andExpect(jsonPath("$.data").value(empty()))
                    .andExpect(jsonPath("$.metadata.totalItems").value(0));
            assertError(read(caller, "/api/products/1"), 404, "E012", "/api/products/1");
            assertError(send(caller, put("/api/products/1"), body("name", "X")), 404, "E012", "/api/products/1");
            assertError(send(caller, delete("/api/products/1"), null), 404, "E012", "/api/products/1");
            assertError(read(caller, "/api/products/1/teams"), 404, "E012", "/api/products/1/teams");
            assertError(send(caller, post("/api/products/1/teams"), body("name", "X")),
                    404, "E012", "/api/products/1/teams");
            assertError(read(caller, "/api/teams/1"), 404, "E013", "/api/teams/1");
            assertError(send(caller, put("/api/teams/1"), body("name", "X")), 404, "E013", "/api/teams/1");
            assertError(send(caller, delete("/api/teams/1"), null), 404, "E013", "/api/teams/1");
            assertError(read(caller, "/api/teams/1/members"), 404, "E013", "/api/teams/1/members");
            assertError(addMember(caller, team, userId("other@example.com")),
                    404, "E013", "/api/teams/1/members");
            assertError(removeMember(caller, team, adminId), 404, "E013", "/api/teams/1/members");
        }

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void peopleOfAnotherOrganizationCannotLeadOrJoinATeam() throws Exception {
        long product = createProduct(admin, "Mobile App");
        long team = createTeam(admin, product, "Core", null);
        signUp("other@example.com", "Other Org");
        long outsider = userId("other@example.com");
        List<String> before = snapshot();

        assertError(send(admin, post("/api/products/1/teams"), body("name", "X", "leadUserId", outsider)),
                404, "E014", "/api/products/1/teams");
        assertError(send(admin, put("/api/teams/1"), body("name", "X", "leadUserId", outsider)),
                404, "E014", "/api/teams/1");
        assertError(addMember(admin, team, outsider), 404, "E014", "/api/teams/1/members");
        assertError(addMember(admin, team, 999), 404, "E014", "/api/teams/1/members");

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void deactivatedPeopleCannotBeAddedButATeamTheyLeadStaysEditable() throws Exception {
        long product = createProduct(admin, "Mobile App");
        long leadId = addUser("lead@example.com", "LEAD", 1);
        long team = createTeam(admin, product, "Core", leadId);
        jdbc.update("UPDATE users SET is_active = FALSE WHERE id = ?", leadId);

        assertError(addMember(admin, team, leadId), 404, "E014", "/api/teams/1/members");
        send(admin, put("/api/teams/1"), body("name", "Renamed", "leadUserId", leadId))
                .andExpect(status().isOk());
    }

    @Test
    void listsArePagedWithMetadata() throws Exception {
        for (int number = 1; number <= 12; number++) {
            createProduct(admin, "Product " + number);
        }

        read(admin, "/api/products").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(10))
                .andExpect(jsonPath("$.data[0].name").value("Product 1"))
                .andExpect(jsonPath("$.metadata.currentPage").value(0))
                .andExpect(jsonPath("$.metadata.pageSize").value(10))
                .andExpect(jsonPath("$.metadata.totalPages").value(2))
                .andExpect(jsonPath("$.metadata.totalItems").value(12));
        read(admin, "/api/products?page=2&size=5").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].name").value(contains("Product 11", "Product 12")))
                .andExpect(jsonPath("$.metadata.currentPage").value(2))
                .andExpect(jsonPath("$.metadata.pageSize").value(5))
                .andExpect(jsonPath("$.metadata.totalPages").value(3))
                .andExpect(jsonPath("$.metadata.totalItems").value(12));
        read(admin, "/api/products?size=100").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(12));
        read(admin, "/api/products?page=5").andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(empty()))
                .andExpect(jsonPath("$.metadata.totalItems").value(12));
    }

    @Test
    void teamAndMemberListsArePagedAndLimitedToTheirParent() throws Exception {
        long product = createProduct(admin, "First");
        long team = createTeam(admin, product, "A", null);
        createTeam(admin, product, "B", null);
        long otherTeam = createTeam(admin, createProduct(admin, "Second"), "C", null);
        long memberId = addUser("member@example.com", "MEMBER", 1);
        addMember(admin, team, adminId).andExpect(status().isCreated());
        addMember(admin, team, memberId).andExpect(status().isCreated());
        addMember(admin, otherTeam, memberId).andExpect(status().isCreated());

        read(admin, "/api/products/1/teams?page=1&size=1").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].name").value(contains("B")))
                .andExpect(jsonPath("$.metadata.currentPage").value(1))
                .andExpect(jsonPath("$.metadata.totalPages").value(2))
                .andExpect(jsonPath("$.metadata.totalItems").value(2));
        read(admin, "/api/teams/1/members?size=1").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].userId").value(contains((int) adminId)))
                .andExpect(jsonPath("$.metadata.totalPages").value(2))
                .andExpect(jsonPath("$.metadata.totalItems").value(2));
    }

    @Test
    void pageParametersOutOfRangeAreRejected() throws Exception {
        createTeam(admin, createProduct(admin, "Mobile App"), "Core", null);

        for (String path : List.of("/api/products", "/api/products/1/teams", "/api/teams/1/members")) {
            assertError(read(admin, path + "?size=101"), 400, "E019", path)
                    .andExpect(jsonPath("$.errors[0].field").value("size"));
            assertError(read(admin, path + "?size=0"), 400, "E019", path);
            assertError(read(admin, path + "?page=-1"), 400, "E018", path)
                    .andExpect(jsonPath("$.errors[0].field").value("page"));
            assertError(read(admin, path + "?page=" + Integer.MAX_VALUE), 400, "E018", path);
            assertError(read(admin, path + "?page=abc"), 400, "E005", path);
        }
    }

    @Test
    void softDeletedRowsDisappearFromListsAndDetails() throws Exception {
        long kept = createProduct(admin, "Kept");
        long removed = createProduct(admin, "Removed");
        createTeam(admin, kept, "Staying", null);
        long team = createTeam(admin, kept, "Leaving", null);
        addMember(admin, team, adminId).andExpect(status().isCreated());

        send(admin, delete("/api/teams/{id}", team), null).andExpect(status().isNoContent());
        send(admin, delete("/api/products/{id}", removed), null).andExpect(status().isNoContent());

        read(admin, "/api/products").andExpect(jsonPath("$.data[*].name").value(contains("Kept")))
                .andExpect(jsonPath("$.metadata.totalItems").value(1));
        read(admin, "/api/products/1/teams").andExpect(jsonPath("$.data[*].name").value(contains("Staying")))
                .andExpect(jsonPath("$.metadata.totalItems").value(1));
        assertError(read(admin, "/api/products/2"), 404, "E012", "/api/products/2");
        assertError(read(admin, "/api/products/2/teams"), 404, "E012", "/api/products/2/teams");
        assertError(send(admin, post("/api/products/2/teams"), body("name", "X")),
                404, "E012", "/api/products/2/teams");
        assertError(send(admin, delete("/api/products/2"), null), 404, "E012", "/api/products/2");
        assertError(read(admin, "/api/teams/2"), 404, "E013", "/api/teams/2");
        assertError(read(admin, "/api/teams/2/members"), 404, "E013", "/api/teams/2/members");
        assertError(send(admin, delete("/api/teams/2"), null), 404, "E013", "/api/teams/2");
        // The rows are still there, only marked.
        assertThat(count("products")).isEqualTo(2);
        assertThat(count("teams")).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT is_deleted FROM team_members", Boolean.class)).isTrue();
    }

    @Test
    void productWithTeamsCannotBeDeletedUntilTheyAreGone() throws Exception {
        long product = createProduct(admin, "Mobile App");
        long team = createTeam(admin, product, "Core", null);

        assertError(send(admin, delete("/api/products/1"), null), 409, "E016", "/api/products/1");

        read(admin, "/api/products/1").andExpect(status().isOk());
        assertThat(projectActions()).doesNotContain("PRODUCT_DELETED");

        send(admin, delete("/api/teams/{id}", team), null).andExpect(status().isNoContent());
        send(admin, delete("/api/products/1"), null).andExpect(status().isNoContent());
    }

    @Test
    void invalidInputListsTheFieldsAndStoresNothing() throws Exception {
        assertError(send(admin, post("/api/products"), body("name", " ", "description", "x".repeat(2001))),
                400, "E005", "/api/products")
                .andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("name", "description")));
        long product = createProduct(admin, "Mobile App");
        assertError(send(admin, post("/api/products/{id}/teams", product), body("name", "x".repeat(101))),
                400, "E005", "/api/products/1/teams")
                .andExpect(jsonPath("$.errors[0].field").value("name"));
        long team = createTeam(admin, product, "Core", null);
        assertError(send(admin, post("/api/teams/{id}/members", team), body()),
                400, "E005", "/api/teams/1/members")
                .andExpect(jsonPath("$.errors[0].field").value("userId"));
        assertError(send(admin, post("/api/teams/{id}/members", team), body("userId", adminId, "role", "BOSS")),
                400, "E006", "/api/teams/1/members");
        assertError(send(admin, delete("/api/teams/{id}/members", team), null),
                400, "E005", "/api/teams/1/members")
                .andExpect(jsonPath("$.errors[0].field").value("userId"));

        assertThat(count("products")).isOne();
        assertThat(count("teams")).isOne();
        assertThat(count("team_members")).isZero();
    }

    @Test
    void membersOfTheOwnOrganizationAreListedByNameForEveryRole() throws Exception {
        addUser("member@example.com", "MEMBER", 1);
        long gone = addUser("gone@example.com", "LEAD", 1);
        jdbc.update("UPDATE users SET is_active = FALSE WHERE id = ?", gone);
        signUp("other@example.com", "Other Org");

        for (MockHttpSession caller : List.of(admin, logIn("member@example.com"))) {
            ResultActions result = read(caller, "/api/members");

            result.andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[*].name").value(contains("Admin", "Colleague")))
                    .andExpect(jsonPath("$.data[*].email")
                            .value(contains("admin@example.com", "member@example.com")))
                    .andExpect(jsonPath("$.data[*].role").value(contains("ADMIN", "MEMBER")))
                    .andExpect(jsonPath("$.data[0].userId").value(adminId))
                    .andExpect(jsonPath("$.data[*].active").value(contains(true, true)))
                    .andExpect(jsonPath("$.metadata.totalItems").value(2));
            // The flag of the membership is part of the list, nothing else of the stored rows is.
            assertThat(result.andReturn().getResponse().getContentAsString())
                    .doesNotContain("\"deleted\"", "\"orgId\"", "passwordHash");
        }
    }

    @Test
    void memberListIsPagedAndNeedsALogin() throws Exception {
        addUser("member@example.com", "MEMBER", 1);

        read(admin, "/api/members?page=1&size=1").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].name").value(contains("Colleague")))
                .andExpect(jsonPath("$.metadata.currentPage").value(1))
                .andExpect(jsonPath("$.metadata.pageSize").value(1))
                .andExpect(jsonPath("$.metadata.totalPages").value(2))
                .andExpect(jsonPath("$.metadata.totalItems").value(2));
        assertError(read(admin, "/api/members?size=101"), 400, "E019", "/api/members");
        assertError(read(admin, "/api/members?page=-1"), 400, "E018", "/api/members");
        assertError(mockMvc.perform(get("/api/members")), 401, "E003", "/api/members");
    }

    @Test
    void everythingNeedsALogin() throws Exception {
        assertError(mockMvc.perform(get("/api/products")), 401, "E003", "/api/products");
        assertError(mockMvc.perform(post("/api/products").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body("name", "X"))), 401, "E003", "/api/products");
        assertError(mockMvc.perform(get("/api/teams/1/members")), 401, "E003", "/api/teams/1/members");
    }

    @Test
    void everyEndpointIsDocumentedWithExamples() throws Exception {
        ResultActions docs = mockMvc.perform(get("/api/v3/api-docs")).andExpect(status().isOk());

        Map<String, List<String>> successes = Map.of(
                "/api/products", List.of("get:200", "post:201"),
                "/api/products/{id}", List.of("get:200", "put:200"),
                "/api/products/{productId}/teams", List.of("get:200", "post:201"),
                "/api/teams/{id}", List.of("get:200", "put:200"),
                "/api/teams/{id}/members", List.of("get:200", "post:201"),
                "/api/members", List.of("get:200"));
        for (var path : successes.entrySet()) {
            for (String operation : path.getValue()) {
                String[] parts = operation.split(":");
                docs.andExpect(jsonPath("$.paths['" + path.getKey() + "']." + parts[0] + ".responses['" + parts[1]
                        + "'].content['application/json'].examples").isNotEmpty());
            }
        }
        for (String path : List.of("/api/products/{id}", "/api/teams/{id}", "/api/teams/{id}/members")) {
            docs.andExpect(jsonPath("$.paths['" + path + "'].delete.responses['204']").exists())
                    .andExpect(jsonPath("$.paths['" + path + "'].delete.responses['200']").doesNotExist());
        }
    }

    private MockHttpSession signUp(String email, String orgName) throws Exception {
        mockMvc.perform(post("/api/auth/signup").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("name", "Admin", "email", email, "password", PASSWORD, "orgName", orgName)))
                .andExpect(status().isCreated());
        return logIn(email);
    }

    private MockHttpSession logIn(String email) throws Exception {
        MockHttpSession session = new MockHttpSession();
        send(session, post("/api/auth/login"), body("email", email, "password", PASSWORD))
                .andExpect(status().isOk());
        return session;
    }

    /** There is no invitation yet, so further people are written straight to the database. */
    private long addUser(String email, String role, long orgId) {
        Long id = jdbc.queryForObject("""
                INSERT INTO users (created_on, updated_on, is_active, is_deleted, name, email, password_hash)
                SELECT now(), now(), TRUE, FALSE, 'Colleague', ?, password_hash FROM users ORDER BY id LIMIT 1
                RETURNING id""", Long.class, email);
        jdbc.update("""
                INSERT INTO org_members (created_on, updated_on, is_active, is_deleted, org_id, user_id, role)
                VALUES (now(), now(), TRUE, FALSE, ?, ?, ?)""", orgId, id, role);
        return id;
    }

    private long userId(String email) {
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    private long createProduct(MockHttpSession session, String name) throws Exception {
        return createdId(send(session, post("/api/products"), body("name", name)));
    }

    private long createTeam(MockHttpSession session, long productId, String name, Long leadUserId)
            throws Exception {
        String json = leadUserId == null ? body("name", name) : body("name", name, "leadUserId", leadUserId);
        return createdId(send(session, post("/api/products/{id}/teams", productId), json));
    }

    private long createdId(ResultActions result) throws Exception {
        String json = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return jsonMapper.readTree(json).path("data").path("id").asLong();
    }

    private ResultActions addMember(MockHttpSession session, long teamId, long userId) throws Exception {
        return send(session, post("/api/teams/{id}/members", teamId), body("userId", userId));
    }

    private ResultActions removeMember(MockHttpSession session, long teamId, long userId) throws Exception {
        return send(session, delete("/api/teams/{id}/members", teamId).param("userId", Long.toString(userId)),
                null);
    }

    private ResultActions read(MockHttpSession session, String path) throws Exception {
        return mockMvc.perform(get(path).session(session));
    }

    private ResultActions send(MockHttpSession session, MockHttpServletRequestBuilder request, String json)
            throws Exception {
        request.session(session).with(csrf());
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mockMvc.perform(request);
    }

    /** A JSON object made of alternating names and values. */
    private String body(Object... namesAndValues) {
        Map<Object, Object> values = new LinkedHashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            values.put(namesAndValues[i], namesAndValues[i + 1]);
        }
        return jsonMapper.writeValueAsString(values);
    }

    private static ResultActions assertError(ResultActions result, int httpStatus, String code, String path)
            throws Exception {
        return result.andExpect(status().is(httpStatus))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.errorCode").value(code))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    private static void assertForbidden(ResultActions result, String path) throws Exception {
        assertError(result, 403, "E004", path).andExpect(jsonPath("$.message").value("Access denied"));
    }

    private static void assertNothingInternal(ResultActions result) throws Exception {
        assertThat(result.andReturn().getResponse().getContentAsString())
                .isNotEmpty()
                .doesNotContain("\"active\"", "\"deleted\"", "\"orgId\"", "passwordHash");
    }

    /** Everything stored by the module, to show that a refused request changed nothing. */
    private List<String> snapshot() {
        List<String> rows = new ArrayList<>();
        for (String table : List.of("products", "teams", "team_members")) {
            rows.addAll(jdbc.queryForList(
                    "SELECT CAST(t AS TEXT) FROM " + table + " t ORDER BY id", String.class));
        }
        rows.addAll(projectActions());
        return rows;
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private List<String> projectActions() {
        return jdbc.queryForList("""
                SELECT action FROM activity_log
                WHERE action LIKE 'PRODUCT%' OR action LIKE 'TEAM%' ORDER BY id""", String.class);
    }
}
