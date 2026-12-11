package dev.agentworkshq.os.projects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.TestcontainersConfiguration;
import jakarta.persistence.EntityManagerFactory;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.hibernate.SessionFactory;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// The complete application with the security filter chain in place.
@SpringBootTest(properties = {"management.health.mail.enabled=false",
        "spring.jpa.properties.hibernate.generate_statistics=true"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TaskApiTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private MockHttpSession admin;
    private long adminId;
    private long product;

    @BeforeEach
    void freshOrganization() throws Exception {
        jdbc.execute("TRUNCATE tasks, team_members, teams, products, activity_log, org_members, organizations, "
                + "users RESTART IDENTITY CASCADE");
        admin = signUp("admin@example.com", "Acme");
        adminId = userId("admin@example.com");
        product = createProduct(admin, "Mobile App");
    }

    @Test
    void createReadUpdateAndDeleteATask() throws Exception {
        long assignee = addUser("jane@example.com", "Jane", "MEMBER", 1);
        long team = createTeam(admin, product, "Core");

        ResultActions created = send(admin, post("/api/products/{id}/tasks", product),
                body("title", "  Fix login  ", "description", "Crashes", "priority", "HIGH",
                        "assigneeId", assignee, "teamId", team, "dueDate", "2030-01-31"));

        created.andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/tasks/1"))
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.title").value("Fix login"))
                .andExpect(jsonPath("$.data.description").value("Crashes"))
                .andExpect(jsonPath("$.data.status").value("TODO"))
                .andExpect(jsonPath("$.data.priority").value("HIGH"))
                .andExpect(jsonPath("$.data.assignee.id").value(assignee))
                .andExpect(jsonPath("$.data.assignee.name").value("Jane"))
                .andExpect(jsonPath("$.data.assignee.active").value(true))
                .andExpect(jsonPath("$.data.reporter.id").value(adminId))
                .andExpect(jsonPath("$.data.reporter.name").value("Admin"))
                .andExpect(jsonPath("$.data.productId").value(product))
                .andExpect(jsonPath("$.data.productName").value("Mobile App"))
                .andExpect(jsonPath("$.data.team.id").value(team))
                .andExpect(jsonPath("$.data.team.name").value("Core"))
                .andExpect(jsonPath("$.data.dueDate").value("2030-01-31"))
                .andExpect(jsonPath("$.data.overdue").value(false))
                .andExpect(jsonPath("$.data.position").value(0))
                .andExpect(jsonPath("$.data.createdOn").isNotEmpty())
                .andExpect(jsonPath("$.data.updatedOn").isNotEmpty());

        read(admin, "/api/tasks/1").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Fix login"));

        send(admin, put("/api/tasks/1"), body("title", "Fix signup", "priority", "LOW"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Fix signup"))
                .andExpect(jsonPath("$.data.description").value(nullValue()))
                .andExpect(jsonPath("$.data.priority").value("LOW"))
                .andExpect(jsonPath("$.data.assignee").value(nullValue()))
                .andExpect(jsonPath("$.data.team").value(nullValue()))
                .andExpect(jsonPath("$.data.dueDate").value(nullValue()));
        assertThat(jdbc.queryForObject("SELECT updated_on > created_on FROM tasks", Boolean.class)).isTrue();

        send(admin, delete("/api/tasks/1"), null).andExpect(status().isNoContent()).andExpect(content().string(""));
        assertThat(jdbc.queryForObject("SELECT is_deleted FROM tasks", Boolean.class)).isTrue();
        assertError(read(admin, "/api/tasks/1"), 404, "E036", "/api/tasks/1");
        assertThat(taskActions()).containsExactly("TASK_CREATED", "TASK_ASSIGNED", "TASK_UPDATED",
                "TASK_ASSIGNED", "TASK_DELETED");
    }

    @Test
    void anOrdinaryCreateUsesDefaultsAndAppendsToTheEndOfItsColumn() throws Exception {
        long first = createTask(admin, product, "title", "First");
        long second = createTask(admin, product, "title", "Second");
        long done = createTask(admin, product, "title", "Finished", "status", "DONE");

        assertThat(positionOf(first)).isZero();
        assertThat(positionOf(second)).isEqualTo(1);
        assertThat(positionOf(done)).isZero();
        read(admin, "/api/tasks/" + first).andExpect(jsonPath("$.data.status").value("TODO"))
                .andExpect(jsonPath("$.data.priority").value("MEDIUM"));
    }

    @Test
    void invalidInputIsRejectedAndStoresNothing() throws Exception {
        String path = "/api/products/1/tasks";
        assertError(send(admin, post(path), body("title", " ")), 400, "E005", path);
        assertError(send(admin, post(path), body("title", "x".repeat(201))), 400, "E005", path);
        assertError(send(admin, post(path), body("title", "ok", "description", "x".repeat(10001))),
                400, "E005", path);
        assertError(send(admin, post(path), body("title", "ok", "status", "BLOCKED")), 400, "E006", path);
        assertError(send(admin, post(path), body("title", "ok", "priority", "NOW")), 400, "E006", path);
        long task = createTask(admin, product, "title", "Fine");
        assertError(send(admin, put("/api/tasks/" + task), body("title", "ok")), 400, "E005",
                "/api/tasks/" + task);
        assertError(send(admin, patch("/api/tasks/" + task + "/move"), body("status", "DONE")), 400, "E005",
                "/api/tasks/" + task + "/move");

        assertThat(count("tasks")).isOne();
        // The longest values that are still allowed.
        createTask(admin, product, "title", "x".repeat(200), "description", "y".repeat(10000));
    }

    @Test
    void listFiltersCombineAndFindTasksByTheirFields() throws Exception {
        long jane = addUser("jane@example.com", "Jane", "MEMBER", 1);
        long team = createTeam(admin, product, "Core");
        createTask(admin, product, "title", "one", "priority", "LOW", "assigneeId", jane);
        createTask(admin, product, "title", "two", "priority", "HIGH", "teamId", team, "status", "DONE");
        createTask(admin, product, "title", "three", "priority", "HIGH", "assigneeId", jane, "teamId", team,
                "dueDate", "2020-01-01");

        assertTitles("/api/products/1/tasks?status=DONE", "two");
        assertTitles("/api/products/1/tasks?priority=HIGH&sort=createdOn&direction=asc", "two", "three");
        assertTitles("/api/products/1/tasks?assigneeId=" + jane + "&direction=asc", "one", "three");
        assertTitles("/api/products/1/tasks?teamId=" + team + "&direction=asc", "two", "three");
        assertTitles("/api/products/1/tasks?dueBefore=2021-01-01", "three");
        assertTitles("/api/products/1/tasks?dueBefore=2020-01-01");
        assertTitles("/api/products/1/tasks?priority=HIGH&assigneeId=" + jane + "&teamId=" + team, "three");
        assertError(read(admin, "/api/products/1/tasks?status=BLOCKED"), 400, "E005", "/api/products/1/tasks");
        assertError(read(admin, "/api/products/1/tasks?dueBefore=soon"), 400, "E005", "/api/products/1/tasks");
    }

    @Test
    void searchMatchesPartsOfTitlesIgnoringCaseAndTreatsWildcardsAsPlainText() throws Exception {
        createTask(admin, product, "title", "100% done");
        createTask(admin, product, "title", "a_b");
        createTask(admin, product, "title", "axb");
        createTask(admin, product, "title", "back\\slash");
        createTask(admin, product, "title", "Plain Title");

        assertTitles("/api/products/1/tasks?search=plain", "Plain Title");
        assertTitles("/api/products/1/tasks?search=N%20TIT", "Plain Title");
        assertTitles("/api/products/1/tasks?search=%25", "100% done");
        assertTitles("/api/products/1/tasks?search=_", "a_b");
        assertTitles("/api/products/1/tasks?search=A_B", "a_b");
        assertTitles("/api/products/1/tasks?search=%5C", "back\\slash");
        assertTitles("/api/products/1/tasks?search=a%25b");
        assertTitles("/api/products/1/tasks?search=%20%20", "Plain Title", "back\\slash", "axb", "a_b", "100% done");
        assertError(read(admin, "/api/products/1/tasks?search=" + "x".repeat(201)), 400, "E005",
                "/api/products/1/tasks");
    }

    @Test
    void sortingUsesOnlyTheAllowedFieldsAndDirections() throws Exception {
        createTask(admin, product, "title", "mid", "priority", "MEDIUM", "dueDate", "2030-02-01");
        createTask(admin, product, "title", "urgent", "priority", "URGENT");
        createTask(admin, product, "title", "low", "priority", "LOW", "dueDate", "2030-01-01");
        createTask(admin, product, "title", "high", "priority", "HIGH", "dueDate", "2030-03-01");
        String path = "/api/products/1/tasks";

        assertTitles(path + "?sort=priority&direction=asc", "low", "mid", "high", "urgent");
        assertTitles(path + "?sort=priority&direction=desc", "urgent", "high", "mid", "low");
        // Tasks without a due date come last either way.
        assertTitles(path + "?sort=dueDate&direction=asc", "low", "mid", "high", "urgent");
        assertTitles(path + "?sort=dueDate&direction=desc", "high", "mid", "low", "urgent");
        assertTitles(path + "?sort=createdOn&direction=asc", "mid", "urgent", "low", "high");
        assertTitles(path + "?sort=createdOn&direction=DESC", "high", "low", "urgent", "mid");
        assertTitles(path, "high", "low", "urgent", "mid");

        assertError(read(admin, path + "?sort=title"), 400, "E039", path);
        assertError(read(admin, path + "?sort=id"), 400, "E039", path);
        assertError(read(admin, path + "?sort=title;drop%20table%20tasks"), 400, "E039", path);
        assertError(read(admin, path + "?direction=sideways"), 400, "E040", path);
        assertThat(count("tasks")).isEqualTo(4);
    }

    @Test
    void listsArePagedWithMetadata() throws Exception {
        for (int number = 1; number <= 12; number++) {
            createTask(admin, product, "title", "Task " + number);
        }
        String path = "/api/products/1/tasks";

        read(admin, path + "?direction=asc").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(10))
                .andExpect(jsonPath("$.data[0].title").value("Task 1"))
                .andExpect(jsonPath("$.metadata.currentPage").value(0))
                .andExpect(jsonPath("$.metadata.pageSize").value(10))
                .andExpect(jsonPath("$.metadata.totalPages").value(2))
                .andExpect(jsonPath("$.metadata.totalItems").value(12));
        read(admin, path + "?direction=asc&page=2&size=5").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].title").value(contains("Task 11", "Task 12")))
                .andExpect(jsonPath("$.metadata.totalPages").value(3));
        read(admin, path + "?size=100").andExpect(jsonPath("$.data.length()").value(12));
        read(admin, path + "?page=5").andExpect(jsonPath("$.data").value(empty()))
                .andExpect(jsonPath("$.metadata.totalItems").value(12));
        assertError(read(admin, path + "?size=101"), 400, "E019", path);
        assertError(read(admin, path + "?size=0"), 400, "E019", path);
        assertError(read(admin, path + "?page=-1"), 400, "E018", path);
        assertError(read(admin, "/api/tasks/mine?size=101"), 400, "E019", "/api/tasks/mine");
    }

    @Test
    void boardGroupsTasksByStatusInPositionOrder() throws Exception {
        long a = createTask(admin, product, "title", "a");
        long b = createTask(admin, product, "title", "b");
        createTask(admin, product, "title", "c", "status", "DONE");
        createTask(admin, product, "title", "d", "status", "IN_REVIEW");
        send(admin, patch("/api/tasks/{id}/move", b), body("status", "TODO", "position", 0))
                .andExpect(status().isOk());

        read(admin, "/api/products/1/board").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.columns.TODO[*].title").value(contains("b", "a")))
                .andExpect(jsonPath("$.data.columns.IN_PROGRESS").value(empty()))
                .andExpect(jsonPath("$.data.columns.IN_REVIEW[*].title").value(contains("d")))
                .andExpect(jsonPath("$.data.columns.DONE[*].title").value(contains("c")))
                .andExpect(jsonPath("$.metadata.itemCount").value(4))
                .andExpect(jsonPath("$.metadata.limit").value(500))
                .andExpect(jsonPath("$.metadata.truncated").value(false));
        assertThat(a).isNotEqualTo(b);
    }

    @Test
    void boardReturnsAtMost500TasksAndSaysWhenItCutOffTheRest() throws Exception {
        insertTasks(250, "TODO", 0);
        insertTasks(251, "DONE", 0);

        read(admin, "/api/products/1/board").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.columns.TODO.length()").value(250))
                .andExpect(jsonPath("$.data.columns.DONE.length()").value(250))
                .andExpect(jsonPath("$.metadata.itemCount").value(500))
                .andExpect(jsonPath("$.metadata.truncated").value(true));

        jdbc.update("DELETE FROM tasks WHERE id = (SELECT MAX(id) FROM tasks)");
        read(admin, "/api/products/1/board")
                .andExpect(jsonPath("$.metadata.itemCount").value(500))
                .andExpect(jsonPath("$.metadata.truncated").value(false));
    }

    @Test
    void movingATaskRenumbersTheColumnsItLeavesAndEnters() throws Exception {
        long a = createTask(admin, product, "title", "a");
        long b = createTask(admin, product, "title", "b");
        long c = createTask(admin, product, "title", "c");
        long d = createTask(admin, product, "title", "d", "status", "DONE");

        move(admin, c, "TODO", 0).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.position").value(0));
        assertColumn("TODO", "c", "a", "b");
        move(admin, a, "TODO", 99).andExpect(jsonPath("$.data.position").value(2));
        assertColumn("TODO", "c", "b", "a");
        // Into another column, and a place far beyond its end.
        move(admin, b, "IN_PROGRESS", 5).andExpect(jsonPath("$.data.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.position").value(0));
        assertColumn("TODO", "c", "a");
        assertColumn("IN_PROGRESS", "b");
        // A negative place is the first one.
        move(admin, d, "TODO", -4).andExpect(jsonPath("$.data.position").value(0));
        assertColumn("TODO", "d", "c", "a");
        assertColumn("DONE");
        move(admin, a, "TODO", 1);
        assertColumn("TODO", "d", "a", "c");
        // Moving to the place it already has changes nothing.
        move(admin, a, "TODO", 1).andExpect(status().isOk());
        assertColumn("TODO", "d", "a", "c");

        // The status counts as moved only when it changes: b and d moved columns, the rest only reordered.
        assertThat(taskActions()).filteredOn("TASK_MOVED"::equals).hasSize(2);
    }

    @Test
    void simultaneousMovesNeverLeaveGapsOrDuplicatePositions() throws Exception {
        List<Long> ids = new ArrayList<>();
        for (int number = 0; number < 16; number++) {
            ids.add(createTask(admin, product, "title", "Task " + number));
        }
        String[] statuses = {"TODO", "IN_PROGRESS", "IN_REVIEW", "DONE"};
        ExecutorService pool = Executors.newFixedThreadPool(16);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            long id = ids.get(i);
            String target = statuses[i % statuses.length];
            int place = i % 3;
            Callable<Integer> job = () -> {
                start.await();
                return move(admin, id, target, place).andReturn().getResponse().getStatus();
            };
            results.add(pool.submit(job));
        }
        start.countDown();
        for (Future<Integer> result : results) {
            assertThat(result.get()).isEqualTo(200);
        }
        pool.shutdown();

        for (String status : statuses) {
            List<Integer> positions = jdbc.queryForList(
                    "SELECT position FROM tasks WHERE status = ? ORDER BY position", Integer.class, status);
            assertThat(positions).isNotEmpty();
            assertThat(positions).containsExactlyElementsOf(java.util.stream.IntStream.range(0, positions.size())
                    .boxed().toList());
        }
        assertThat(count("tasks")).isEqualTo(16);
    }

    @Test
    void simultaneousCreatesGetDifferentPlacesAtTheEnd() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            String title = "Task " + i;
            results.add(pool.submit(() -> {
                start.await();
                return send(admin, post("/api/products/1/tasks"), body("title", title))
                        .andReturn().getResponse().getStatus();
            }));
        }
        start.countDown();
        for (Future<Integer> result : results) {
            assertThat(result.get()).isEqualTo(201);
        }
        pool.shutdown();

        assertThat(jdbc.queryForList("SELECT position FROM tasks ORDER BY position", Integer.class))
                .containsExactly(0, 1, 2, 3, 4, 5, 6, 7);
    }

    @Test
    void ordinaryMembersChangeOnlyTasksTheyAreAssignedToOrHaveReported() throws Exception {
        long mia = addUser("mia@example.com", "Mia", "MEMBER", 1);
        long max = addUser("max@example.com", "Max", "MEMBER", 1);
        MockHttpSession miaSession = logIn("mia@example.com");
        MockHttpSession maxSession = logIn("max@example.com");
        long assignedToMia = createTask(admin, product, "title", "assigned", "assigneeId", mia);
        long reportedByMax = createTask(maxSession, product, "title", "reported");
        long foreign = createTask(admin, product, "title", "foreign");
        String edit = body("title", "Changed", "priority", "LOW");

        // Everybody in the organization can read every task.
        read(miaSession, "/api/tasks/" + foreign).andExpect(status().isOk());
        read(miaSession, "/api/products/1/tasks").andExpect(status().isOk());
        read(miaSession, "/api/products/1/board").andExpect(status().isOk());

        // The assignee edits and moves; the reporter does too.
        send(miaSession, put("/api/tasks/" + assignedToMia), body("title", "Changed", "priority", "LOW",
                "assigneeId", mia)).andExpect(status().isOk());
        move(miaSession, assignedToMia, "IN_PROGRESS", 0).andExpect(status().isOk());
        send(maxSession, put("/api/tasks/" + reportedByMax), edit).andExpect(status().isOk());
        move(maxSession, reportedByMax, "DONE", 0).andExpect(status().isOk());

        // A stranger can do neither, and nothing changes.
        List<String> before = snapshot();
        assertForbidden(send(miaSession, put("/api/tasks/" + reportedByMax), edit), "/api/tasks/" + reportedByMax);
        assertForbidden(send(miaSession, put("/api/tasks/" + foreign), edit), "/api/tasks/" + foreign);
        assertForbidden(move(miaSession, foreign, "DONE", 0), "/api/tasks/" + foreign + "/move");
        assertForbidden(move(maxSession, assignedToMia, "DONE", 0), "/api/tasks/" + assignedToMia + "/move");
        // Nobody below lead deletes tasks, not even their own.
        assertForbidden(send(maxSession, delete("/api/tasks/" + reportedByMax), null),
                "/api/tasks/" + reportedByMax);
        assertForbidden(send(miaSession, delete("/api/tasks/" + assignedToMia), null),
                "/api/tasks/" + assignedToMia);
        assertThat(snapshot()).isEqualTo(before);

        // Taking a task for oneself and giving up one's own are allowed, handing it to others is not.
        send(maxSession, put("/api/tasks/" + reportedByMax), body("title", "Changed", "priority", "LOW",
                "assigneeId", max)).andExpect(status().isOk());
        before = snapshot();
        assertForbidden(send(maxSession, put("/api/tasks/" + reportedByMax),
                body("title", "Changed", "priority", "LOW", "assigneeId", mia)), "/api/tasks/" + reportedByMax);
        assertForbidden(send(miaSession, put("/api/tasks/" + assignedToMia),
                body("title", "Changed", "priority", "LOW", "assigneeId", max)), "/api/tasks/" + assignedToMia);
        assertThat(snapshot()).isEqualTo(before);
        send(maxSession, put("/api/tasks/" + reportedByMax), edit).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assignee").value(nullValue()));

        // Creating is open to all, but only for oneself or nobody.
        send(miaSession, post("/api/products/1/tasks"), body("title", "Own", "assigneeId", mia))
                .andExpect(status().isCreated());
        send(miaSession, post("/api/products/1/tasks"), body("title", "Unassigned")).andExpect(status().isCreated());
        before = snapshot();
        assertForbidden(send(miaSession, post("/api/products/1/tasks"), body("title", "Other", "assigneeId", max)),
                "/api/products/1/tasks");
        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void anotherPersonsTaskCannotBeLetGoOfByAnOrdinaryMember() throws Exception {
        long mia = addUser("mia@example.com", "Mia", "MEMBER", 1);
        long max = addUser("max@example.com", "Max", "MEMBER", 1);
        MockHttpSession miaSession = logIn("mia@example.com");
        // Mia reported the task, but Max has it: she cannot take it away from him by unassigning.
        long task = createTask(miaSession, product, "title", "Shared");
        send(admin, put("/api/tasks/" + task), body("title", "Shared", "priority", "LOW", "assigneeId", max))
                .andExpect(status().isOk());

        assertForbidden(send(miaSession, put("/api/tasks/" + task), body("title", "Shared", "priority", "LOW")),
                "/api/tasks/" + task);
        send(miaSession, put("/api/tasks/" + task), body("title", "Shared", "priority", "LOW", "assigneeId", mia))
                .andExpect(status().isOk());
    }

    @Test
    void leadsDoEverythingAdministratorsDo() throws Exception {
        long mia = addUser("mia@example.com", "Mia", "MEMBER", 1);
        addUser("lead@example.com", "Lead", "LEAD", 1);
        MockHttpSession lead = logIn("lead@example.com");
        long task = createTask(admin, product, "title", "Anyone's");

        send(lead, put("/api/tasks/" + task), body("title", "Edited", "priority", "URGENT", "assigneeId", mia))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.assignee.id").value(mia));
        move(lead, task, "DONE", 0).andExpect(status().isOk());
        createTask(lead, product, "title", "By lead", "assigneeId", mia);
        send(lead, delete("/api/tasks/" + task), null).andExpect(status().isNoContent());
    }

    @Test
    void otherOrganizationsSeeAndChangeNothing() throws Exception {
        long team = createTeam(admin, product, "Core");
        long task = createTask(admin, product, "title", "Secret", "teamId", team);
        MockHttpSession outsiderAdmin = signUp("other@example.com", "Other Org");
        addUser("outsider@example.com", "Outsider", "MEMBER", 2);
        MockHttpSession outsiderMember = logIn("outsider@example.com");
        long outsiderProduct = createProduct(outsiderAdmin, "Theirs");
        List<String> before = snapshot();

        for (MockHttpSession caller : List.of(outsiderAdmin, outsiderMember)) {
            String one = "/api/tasks/" + task;
            assertError(read(caller, one), 404, "E036", one);
            assertError(send(caller, put(one), body("title", "X", "priority", "LOW")), 404, "E036", one);
            assertError(move(caller, task, "DONE", 0), 404, "E036", one + "/move");
            assertError(send(caller, delete(one), null), 404, "E036", one);
            assertError(read(caller, "/api/products/1/tasks"), 404, "E012", "/api/products/1/tasks");
            assertError(read(caller, "/api/products/1/board"), 404, "E012", "/api/products/1/board");
            assertError(send(caller, post("/api/products/1/tasks"), body("title", "X")), 404, "E012",
                    "/api/products/1/tasks");
            read(caller, "/api/tasks/mine").andExpect(status().isOk()).andExpect(jsonPath("$.data").value(empty()));
        }
        // A team or person of another organization cannot be used either.
        assertError(send(outsiderAdmin, post("/api/products/{id}/tasks", outsiderProduct),
                body("title", "X", "teamId", team)), 404, "E013", "/api/products/2/tasks");
        assertError(send(outsiderAdmin, post("/api/products/{id}/tasks", outsiderProduct),
                body("title", "X", "assigneeId", adminId)), 400, "E037", "/api/products/2/tasks");
        assertError(send(admin, post("/api/products/1/tasks"),
                body("title", "X", "assigneeId", userId("other@example.com"))), 400, "E037",
                "/api/products/1/tasks");
        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void theAssigneeMustBeAnActiveMemberOfTheOrganization() throws Exception {
        long gone = addUser("gone@example.com", "Gone", "MEMBER", 1);
        long removed = addUser("removed@example.com", "Removed", "MEMBER", 1);
        jdbc.update("UPDATE org_members SET is_active = FALSE WHERE user_id = ?", gone);
        jdbc.update("UPDATE org_members SET is_deleted = TRUE WHERE user_id = ?", removed);
        long task = createTask(admin, product, "title", "Work");
        String path = "/api/products/1/tasks";

        assertError(send(admin, post(path), body("title", "X", "assigneeId", gone)), 400, "E037", path);
        assertError(send(admin, post(path), body("title", "X", "assigneeId", removed)), 400, "E037", path);
        assertError(send(admin, post(path), body("title", "X", "assigneeId", 9999)), 400, "E037", path);
        assertError(send(admin, put("/api/tasks/" + task),
                body("title", "X", "priority", "LOW", "assigneeId", gone)), 400, "E037", "/api/tasks/" + task);
        jdbc.update("UPDATE users SET is_active = FALSE WHERE id = ?", removed);
        assertThat(count("tasks")).isOne();
    }

    @Test
    void aDeactivatedOrRemovedAssigneeShowsAsInactiveAndDoesNotBlockEdits() throws Exception {
        long jane = addUser("jane@example.com", "Jane", "MEMBER", 1);
        long task = createTask(admin, product, "title", "Work", "assigneeId", jane);
        long reporterGone = addUser("rep@example.com", "Rep", "MEMBER", 1);
        long reported = createTask(logIn("rep@example.com"), product, "title", "Reported");

        jdbc.update("UPDATE org_members SET is_active = FALSE WHERE user_id = ?", jane);
        read(admin, "/api/tasks/" + task).andExpect(jsonPath("$.data.assignee.id").value(jane))
                .andExpect(jsonPath("$.data.assignee.name").value("Jane"))
                .andExpect(jsonPath("$.data.assignee.active").value(false));
        send(admin, put("/api/tasks/" + task), body("title", "Renamed", "priority", "HIGH", "assigneeId", jane))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Renamed"))
                .andExpect(jsonPath("$.data.assignee.active").value(false));
        move(admin, task, "DONE", 0).andExpect(status().isOk());

        // Someone who left the organization cannot be named any more.
        jdbc.update("UPDATE org_members SET is_deleted = TRUE WHERE user_id IN (?, ?)", jane, reporterGone);
        read(admin, "/api/tasks/" + task).andExpect(jsonPath("$.data.assignee.id").value(jane))
                .andExpect(jsonPath("$.data.assignee.name").value(nullValue()))
                .andExpect(jsonPath("$.data.assignee.active").value(false));
        read(admin, "/api/tasks/" + reported).andExpect(jsonPath("$.data.reporter.id").value(reporterGone))
                .andExpect(jsonPath("$.data.reporter.name").value(nullValue()));
        assertThat(jdbc.queryForObject("SELECT assignee_user_id FROM tasks WHERE id = ?", Long.class, task))
                .isEqualTo(jane);
    }

    @Test
    void theTeamMustBelongToTheSameProduct() throws Exception {
        long otherProduct = createProduct(admin, "Web App");
        long ownTeam = createTeam(admin, product, "Own");
        long otherTeam = createTeam(admin, otherProduct, "Other");
        long task = createTask(admin, product, "title", "Work", "teamId", ownTeam);
        String path = "/api/products/1/tasks";

        assertError(send(admin, post(path), body("title", "X", "teamId", otherTeam)), 400, "E038", path);
        assertError(send(admin, put("/api/tasks/" + task),
                body("title", "X", "priority", "LOW", "teamId", otherTeam)), 400, "E038", "/api/tasks/" + task);
        assertError(send(admin, post(path), body("title", "X", "teamId", 9999)), 404, "E013", path);
        send(admin, put("/api/tasks/" + task), body("title", "X", "priority", "LOW", "teamId", ownTeam))
                .andExpect(status().isOk());

        // A deleted team leaves the task without a team in the response, and the task stays editable.
        send(admin, delete("/api/teams/" + ownTeam), null).andExpect(status().isNoContent());
        read(admin, "/api/tasks/" + task).andExpect(jsonPath("$.data.team").value(nullValue()));
        send(admin, put("/api/tasks/" + task), body("title", "Y", "priority", "LOW", "teamId", ownTeam))
                .andExpect(status().isOk());
        assertError(send(admin, post(path), body("title", "X", "teamId", ownTeam)), 404, "E013", path);
    }

    @Test
    void aTaskIsOverdueWhenItsDueDateHasPassedAndItIsNotDone() throws Exception {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        createTask(admin, product, "title", "late", "dueDate", today.minusDays(2).toString());
        createTask(admin, product, "title", "late but done", "dueDate", today.minusDays(2).toString(),
                "status", "DONE");
        createTask(admin, product, "title", "future", "dueDate", today.plusDays(2).toString());
        createTask(admin, product, "title", "no date");
        long toBeFinished = createTask(admin, product, "title", "late in review",
                "dueDate", today.minusDays(1).toString(), "status", "IN_REVIEW");

        read(admin, "/api/tasks/1").andExpect(jsonPath("$.data.overdue").value(true));
        read(admin, "/api/tasks/2").andExpect(jsonPath("$.data.overdue").value(false));
        read(admin, "/api/tasks/3").andExpect(jsonPath("$.data.overdue").value(false));
        read(admin, "/api/tasks/4").andExpect(jsonPath("$.data.overdue").value(false));
        assertTitles("/api/products/1/tasks?overdue=true&direction=asc", "late", "late in review");
        assertTitles("/api/products/1/tasks?overdue=false&direction=asc", "late but done", "future", "no date");

        move(admin, toBeFinished, "DONE", 0).andExpect(jsonPath("$.data.overdue").value(false));
        assertTitles("/api/products/1/tasks?overdue=true", "late");
        assertTitles("/api/products/1/tasks?dueBefore=" + today, "late in review", "late but done", "late");
    }

    @Test
    void myTasksAreTheOnesAssignedToTheCallerInEveryProductWithTheSameFilters() throws Exception {
        long mia = addUser("mia@example.com", "Mia", "MEMBER", 1);
        long other = createProduct(admin, "Web App");
        createTask(admin, product, "title", "mine 1", "assigneeId", mia, "priority", "LOW");
        createTask(admin, other, "title", "mine 2", "assigneeId", mia, "priority", "HIGH");
        createTask(admin, product, "title", "mine 3 done", "assigneeId", mia, "status", "DONE");
        createTask(admin, product, "title", "not mine");
        createTask(admin, product, "title", "admins", "assigneeId", adminId);
        MockHttpSession miaSession = logIn("mia@example.com");

        assertTitlesOf(miaSession, "/api/tasks/mine?direction=asc", "mine 1", "mine 2", "mine 3 done");
        assertTitlesOf(miaSession, "/api/tasks/mine?status=DONE", "mine 3 done");
        assertTitlesOf(miaSession, "/api/tasks/mine?sort=priority&direction=desc", "mine 2", "mine 3 done",
                "mine 1");
        assertTitlesOf(miaSession, "/api/tasks/mine?search=MINE%202", "mine 2");
        assertTitlesOf(admin, "/api/tasks/mine", "admins");
        read(miaSession, "/api/tasks/mine?size=2&direction=asc").andExpect(jsonPath("$.metadata.totalItems").value(3))
                .andExpect(jsonPath("$.metadata.totalPages").value(2))
                .andExpect(jsonPath("$.data[0].productName").value("Mobile App"))
                .andExpect(jsonPath("$.data[1].productName").value("Web App"));
        assertError(read(miaSession, "/api/tasks/mine?sort=title"), 400, "E039", "/api/tasks/mine");
        assertError(mockMvc.perform(get("/api/tasks/mine")), 401, "E003", "/api/tasks/mine");
    }

    @Test
    void deletedTasksDisappearFromListBoardAndMine() throws Exception {
        long mia = addUser("mia@example.com", "Mia", "MEMBER", 1);
        long kept = createTask(admin, product, "title", "kept", "assigneeId", mia);
        long removed = createTask(admin, product, "title", "removed", "assigneeId", mia);
        send(admin, delete("/api/tasks/" + removed), null).andExpect(status().isNoContent());

        assertTitles("/api/products/1/tasks", "kept");
        assertTitlesOf(logIn("mia@example.com"), "/api/tasks/mine", "kept");
        read(admin, "/api/products/1/board").andExpect(jsonPath("$.data.columns.TODO[*].title").value(contains("kept")))
                .andExpect(jsonPath("$.metadata.itemCount").value(1));
        assertError(read(admin, "/api/tasks/" + removed), 404, "E036", "/api/tasks/" + removed);
        assertError(send(admin, put("/api/tasks/" + removed), body("title", "X", "priority", "LOW")),
                404, "E036", "/api/tasks/" + removed);
        assertError(move(admin, removed, "DONE", 0), 404, "E036", "/api/tasks/" + removed + "/move");
        assertError(send(admin, delete("/api/tasks/" + removed), null), 404, "E036", "/api/tasks/" + removed);
        assertThat(count("tasks")).isEqualTo(2);
        assertThat(kept).isNotEqualTo(removed);
    }

    @Test
    void deletingAProductDeletesItsTasksEverywhere() throws Exception {
        long mia = addUser("mia@example.com", "Mia", "MEMBER", 1);
        long other = createProduct(admin, "Web App");
        long inProduct = createTask(admin, product, "title", "goes", "assigneeId", mia);
        createTask(admin, product, "title", "goes too", "status", "DONE");
        createTask(admin, other, "title", "stays", "assigneeId", mia);

        send(admin, delete("/api/products/" + product), null).andExpect(status().isNoContent());

        assertThat(jdbc.queryForList("SELECT title FROM tasks WHERE is_deleted = FALSE", String.class))
                .containsExactly("stays");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tasks WHERE is_deleted AND updated_on > created_on",
                Integer.class)).isEqualTo(2);
        assertError(read(admin, "/api/tasks/" + inProduct), 404, "E036", "/api/tasks/" + inProduct);
        assertError(read(admin, "/api/products/1/tasks"), 404, "E012", "/api/products/1/tasks");
        assertError(read(admin, "/api/products/1/board"), 404, "E012", "/api/products/1/board");
        assertTitlesOf(logIn("mia@example.com"), "/api/tasks/mine", "stays");
        assertThat(taskActions()).doesNotContain("TASK_DELETED");
    }

    @Test
    void namesAreResolvedForAWholePageInTheSameNumberOfQueries() throws Exception {
        long team = createTeam(admin, product, "Core");
        long other = createProduct(admin, "Web App");
        createTask(admin, product, "title", "warm up", "assigneeId", adminId, "teamId", team);
        read(admin, "/api/products/1/tasks");

        int small = queriesFor("/api/products/1/tasks");
        for (int number = 0; number < 12; number++) {
            long person = addUser("person" + number + "@example.com", "Person " + number, "MEMBER", 1);
            long anotherTeam = number % 2 == 0 ? team : createTeam(admin, product, "Team " + number);
            createTask(logIn("person" + number + "@example.com"), number % 3 == 0 ? other : product,
                    "title", "Task " + number, "assigneeId", person,
                    "teamId", number % 3 == 0 ? null : anotherTeam);
        }
        int large = queriesFor("/api/products/1/tasks");

        assertThat(large).isEqualTo(small);
        assertThat(queriesFor("/api/tasks/mine")).isEqualTo(queriesFor("/api/tasks/mine"));
        read(admin, "/api/products/1/tasks?size=100").andExpect(jsonPath("$.data.length()").value(9));
        assertThat(queriesFor("/api/products/1/board")).isLessThanOrEqualTo(small);
        // The names themselves are there.
        read(admin, "/api/products/1/tasks?size=100&direction=asc")
                .andExpect(jsonPath("$.data[1].assignee.name").value("Person 1"))
                .andExpect(jsonPath("$.data[1].reporter.name").value("Person 1"))
                .andExpect(jsonPath("$.data[1].productName").value("Mobile App"));
    }

    @Test
    void responsesContainTheDocumentedFieldsAndNothingInternal() throws Exception {
        long jane = addUser("jane@example.com", "Jane", "MEMBER", 1);
        long team = createTeam(admin, product, "Core");
        long task = createTask(admin, product, "title", "Work", "assigneeId", jane, "teamId", team);

        List<String> responses = new ArrayList<>();
        responses.add(read(admin, "/api/tasks/" + task).andReturn().getResponse().getContentAsString());
        responses.add(read(admin, "/api/products/1/tasks").andReturn().getResponse().getContentAsString());
        responses.add(read(admin, "/api/products/1/board").andReturn().getResponse().getContentAsString());
        responses.add(read(admin, "/api/tasks/mine").andReturn().getResponse().getContentAsString());
        responses.add(move(admin, task, "DONE", 0).andReturn().getResponse().getContentAsString());

        for (String json : responses) {
            assertThat(json).doesNotContain("\"deleted\"", "\"orgId\"", "assigneeUserId", "reporterUserId",
                    "\"teamId\"", "\"product\"", "passwordHash", "\"email\"", "hibernate");
        }
        JsonNode data = jsonMapper.readTree(responses.get(0)).path("data");
        assertThat(data.propertyNames()).containsExactlyInAnyOrder("id", "title", "description", "status",
                "priority", "assignee", "reporter", "productId", "productName", "team", "goal", "dueDate", "overdue",
                "position", "createdOn", "updatedOn");
        assertThat(data.path("assignee").propertyNames()).containsExactlyInAnyOrder("id", "name", "active");
        assertThat(data.path("reporter").propertyNames()).containsExactlyInAnyOrder("id", "name");
        assertThat(data.path("team").propertyNames()).containsExactlyInAnyOrder("id", "name");
    }

    @Test
    void activityEntriesHoldOnlyIdsAndTheNewStatus() throws Exception {
        long jane = addUser("jane@example.com", "Jane", "MEMBER", 1);
        long task = createTask(admin, product, "title", "Top secret title", "description", "Top secret text",
                "assigneeId", jane);
        send(admin, put("/api/tasks/" + task), body("title", "Other secret", "description", "More secrets",
                "priority", "LOW", "assigneeId", jane)).andExpect(status().isOk());
        move(admin, task, "DONE", 0);
        move(admin, task, "DONE", 0);
        send(admin, delete("/api/tasks/" + task), null);

        assertThat(jdbc.queryForList("SELECT action, detail FROM activity_log WHERE action LIKE 'TASK%' ORDER BY id"))
                .extracting(row -> row.get("action") + ": " + row.get("detail"))
                .containsExactly("TASK_CREATED: task 1, product 1", "TASK_ASSIGNED: task 1, assignee " + jane,
                        "TASK_UPDATED: task 1", "TASK_MOVED: task 1, status DONE", "TASK_DELETED: task 1");
        assertThat(jdbc.queryForList("SELECT user_id, org_id FROM activity_log WHERE action = 'TASK_CREATED'"))
                .singleElement().satisfies(row -> assertThat(row)
                        .containsEntry("user_id", adminId).containsEntry("org_id", 1L));
    }

    @Test
    void everyTaskEndpointNeedsALogin() throws Exception {
        assertError(mockMvc.perform(get("/api/products/1/tasks")), 401, "E003", "/api/products/1/tasks");
        assertError(mockMvc.perform(get("/api/products/1/board")), 401, "E003", "/api/products/1/board");
        assertError(mockMvc.perform(get("/api/tasks/1")), 401, "E003", "/api/tasks/1");
        assertError(mockMvc.perform(patch("/api/tasks/1/move").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body("status", "DONE", "position", 0))), 401, "E003", "/api/tasks/1/move");
    }

    @Test
    void everyTaskEndpointIsDocumentedWithExamples() throws Exception {
        ResultActions docs = mockMvc.perform(get("/api/v3/api-docs")).andExpect(status().isOk());

        Map<String, List<String>> successes = Map.of(
                "/api/products/{productId}/tasks", List.of("get:200", "post:201"),
                "/api/products/{productId}/board", List.of("get:200"),
                "/api/tasks/{id}", List.of("get:200", "put:200"),
                "/api/tasks/{id}/move", List.of("patch:200"),
                "/api/tasks/mine", List.of("get:200"));
        for (var path : successes.entrySet()) {
            for (String operation : path.getValue()) {
                String[] parts = operation.split(":");
                docs.andExpect(jsonPath("$.paths['" + path.getKey() + "']." + parts[0] + ".responses['" + parts[1]
                        + "'].content['application/json'].examples").isNotEmpty());
            }
        }
        docs.andExpect(jsonPath("$.paths['/api/tasks/{id}'].delete.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{id}'].delete.responses['200']").doesNotExist());
    }

    // ---- helpers ----

    private int queriesFor(String path) throws Exception {
        SessionFactory sessions = entityManagerFactory.unwrap(SessionFactory.class);
        sessions.getStatistics().clear();
        read(admin, path).andExpect(status().isOk());
        return (int) sessions.getStatistics().getPrepareStatementCount();
    }

    private void insertTasks(int count, String status, int firstPosition) {
        jdbc.update("""
                INSERT INTO tasks (created_on, updated_on, is_active, is_deleted, product_id, title, status,
                                   priority, reporter_user_id, position)
                SELECT now(), now(), TRUE, FALSE, 1, 'Task ' || g, ?, 'LOW', ?, g + ?
                FROM generate_series(0, ?) g""", status, adminId, firstPosition, count - 1);
    }

    private ResultActions move(MockHttpSession session, long id, String status, int position) throws Exception {
        return send(session, patch("/api/tasks/{id}/move", id), body("status", status, "position", position));
    }

    private void assertColumn(String status, String... titles) {
        assertThat(jdbc.queryForList("SELECT title FROM tasks WHERE status = ? ORDER BY position", String.class,
                status)).containsExactly(titles);
        List<Integer> positions = jdbc.queryForList(
                "SELECT position FROM tasks WHERE status = ? ORDER BY position", Integer.class, status);
        assertThat(positions).containsExactlyElementsOf(
                java.util.stream.IntStream.range(0, titles.length).boxed().toList());
    }

    private int positionOf(long id) {
        return jdbc.queryForObject("SELECT position FROM tasks WHERE id = ?", Integer.class, id);
    }

    private void assertTitles(String path, String... titles) throws Exception {
        assertTitlesOf(admin, path, titles);
    }

    private void assertTitlesOf(MockHttpSession session, String path, String... titles) throws Exception {
        String json = read(session, path).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<String> found = new ArrayList<>();
        jsonMapper.readTree(json).path("data").forEach(task -> found.add(task.path("title").asString()));
        assertThat(found).as(path).containsExactly(titles);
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

    /** There is no invitation here, so further people are written straight to the database. */
    private long addUser(String email, String name, String role, long orgId) {
        Long id = jdbc.queryForObject("""
                INSERT INTO users (created_on, updated_on, is_active, is_deleted, name, email, password_hash)
                SELECT now(), now(), TRUE, FALSE, ?, ?, password_hash FROM users ORDER BY id LIMIT 1
                RETURNING id""", Long.class, name, email);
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

    private long createTeam(MockHttpSession session, long productId, String name) throws Exception {
        return createdId(send(session, post("/api/products/{id}/teams", productId), body("name", name)));
    }

    /** Creates a task from alternating field names and values; a null value leaves the field out. */
    private long createTask(MockHttpSession session, long productId, Object... namesAndValues) throws Exception {
        return createdId(send(session, post("/api/products/{id}/tasks", productId), body(namesAndValues)));
    }

    private long createdId(ResultActions result) throws Exception {
        String json = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return jsonMapper.readTree(json).path("data").path("id").asLong();
    }

    private ResultActions read(MockHttpSession session, String path) throws Exception {
        // The paths are written as they go over the wire, so they must not be encoded a second time.
        return mockMvc.perform(get(java.net.URI.create(path)).session(session));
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
            if (namesAndValues[i + 1] != null) {
                values.put(namesAndValues[i], namesAndValues[i + 1]);
            }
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

    /** Everything stored for tasks, to show that a refused request changed nothing. */
    private List<String> snapshot() {
        List<String> rows = new ArrayList<>(jdbc.queryForList(
                "SELECT CAST(t AS TEXT) FROM tasks t ORDER BY id", String.class));
        rows.addAll(taskActions());
        return rows;
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private List<String> taskActions() {
        return jdbc.queryForList("SELECT action FROM activity_log WHERE action LIKE 'TASK%' ORDER BY id",
                String.class);
    }
}
