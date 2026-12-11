package dev.agentworkshq.os.projects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.ApiTestSupport;
import dev.agentworkshq.os.TestcontainersConfiguration;
import jakarta.persistence.EntityManagerFactory;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

// The complete application with the security filter chain in place.
@SpringBootTest(properties = {"management.health.mail.enabled=false",
        "spring.jpa.properties.hibernate.generate_statistics=true"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class GoalApiTest extends ApiTestSupport {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private MockHttpSession admin;
    private long adminId;
    private long product;

    @BeforeEach
    void organizationWithAProduct() throws Exception {
        admin = signUp("admin@example.com", "Acme");
        adminId = userId("admin@example.com");
        product = createProduct(admin, "Mobile App");
    }

    // ---- create, read, update, delete ----

    @Test
    void createReadUpdateAndDeleteAGoal() throws Exception {
        long jane = addUser("jane@example.com", "MEMBER", 1);

        ResultActions created = send(admin, post("/api/products/{id}/goals", product),
                body("title", "  Ship version 1  ", "description", "The first release", "ownerId", jane,
                        "startDate", "2030-01-01", "dueDate", "2030-06-30"));

        created.andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/goals/1"))
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.productId").value(product))
                .andExpect(jsonPath("$.data.productName").value("Mobile App"))
                .andExpect(jsonPath("$.data.title").value("Ship version 1"))
                .andExpect(jsonPath("$.data.description").value("The first release"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.owner.id").value(jane))
                .andExpect(jsonPath("$.data.owner.name").value("jane"))
                .andExpect(jsonPath("$.data.owner.active").value(true))
                .andExpect(jsonPath("$.data.startDate").value("2030-01-01"))
                .andExpect(jsonPath("$.data.dueDate").value("2030-06-30"))
                .andExpect(jsonPath("$.data.progress.totalTasks").value(0))
                .andExpect(jsonPath("$.data.progress.doneTasks").value(0))
                .andExpect(jsonPath("$.data.progress.inProgressTasks").value(0))
                .andExpect(jsonPath("$.data.progress.overdueTasks").value(0))
                .andExpect(jsonPath("$.data.progress.percent").value(0))
                .andExpect(jsonPath("$.data.health").value("NOT_STARTED"))
                .andExpect(jsonPath("$.data.createdOn").isNotEmpty())
                .andExpect(jsonPath("$.data.updatedOn").isNotEmpty());
        assertNothingInternal(created);
        assertThat(fieldNames(json(created).path("data"))).containsExactly("createdOn", "description", "dueDate",
                "health", "id", "owner", "productId", "productName", "progress", "startDate", "status", "title", "updatedOn");
        assertThat(fieldNames(json(created).path("data").path("progress"))).containsExactly("doneTasks",
                "inProgressTasks", "overdueTasks", "percent", "totalTasks");

        read(admin, "/api/goals/1").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Ship version 1"));

        send(admin, put("/api/goals/1"), body("title", "Ship version 2", "status", "ACHIEVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Ship version 2"))
                .andExpect(jsonPath("$.data.description").value(nullValue()))
                .andExpect(jsonPath("$.data.status").value("ACHIEVED"))
                .andExpect(jsonPath("$.data.owner").value(nullValue()))
                .andExpect(jsonPath("$.data.startDate").value(nullValue()))
                .andExpect(jsonPath("$.data.dueDate").value(nullValue()))
                .andExpect(jsonPath("$.data.health").value("ACHIEVED"));
        assertThat(jdbc.queryForObject("SELECT updated_on > created_on FROM goals", Boolean.class)).isTrue();

        send(admin, delete("/api/goals/1"), null).andExpect(status().isNoContent()).andExpect(content().string(""));
        assertThat(jdbc.queryForObject("SELECT is_deleted FROM goals", Boolean.class)).isTrue();
        assertError(read(admin, "/api/goals/1"), 404, "E042", "/api/goals/1");
        assertThat(goalActions()).containsExactly("GOAL_CREATED", "GOAL_UPDATED", "GOAL_STATUS_CHANGED",
                "GOAL_DELETED");
    }

    @Test
    void aNewGoalCanStartWithAnotherStatus() throws Exception {
        send(admin, post("/api/products/{id}/goals", product), body("title", "Done already", "status", "ARCHIVED"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.data.health").value("ARCHIVED"));
    }

    @Test
    void invalidInputIsRejectedAndStoresNothing() throws Exception {
        String path = "/api/products/" + product + "/goals";
        assertError(send(admin, post(path), body("title", " ")), 400, "E005", path)
                .andExpect(jsonPath("$.errors[0].field").value("title"));
        assertError(send(admin, post(path), body("title", "x".repeat(201))), 400, "E005", path);
        assertError(send(admin, post(path), body("title", "ok", "description", "x".repeat(5001))), 400, "E005", path);
        assertError(send(admin, post(path), body("title", "ok", "startDate", "2030-02-01", "dueDate", "2030-01-01")),
                400, "E047", path);
        assertError(send(admin, post(path), body("title", "ok", "ownerId", 9999)), 400, "E043", path);
        send(admin, post(path), body("title", "ok", "status", "FINISHED")).andExpect(status().isBadRequest());
        send(admin, post(path), body("title", "ok", "dueDate", "tomorrow")).andExpect(status().isBadRequest());
        // The longest allowed title and description are fine.
        send(admin, post(path), body("title", "x".repeat(200), "description", "y".repeat(5000)))
                .andExpect(status().isCreated());

        assertThat(count("goals")).isEqualTo(1);

        long goal = createGoal(admin, product, "title", "Real");
        String update = "/api/goals/" + goal;
        assertError(send(admin, put(update), body("title", "Real")), 400, "E005", update)
                .andExpect(jsonPath("$.errors[0].field").value("status"));
        assertError(send(admin, put(update), body("title", "", "status", "ACTIVE")), 400, "E005", update);
        assertError(send(admin, put(update), body("title", "Real", "status", "ACTIVE", "startDate", "2030-02-01",
                "dueDate", "2030-01-01")), 400, "E047", update);
        assertThat(jdbc.queryForObject("SELECT title FROM goals WHERE id = ?", String.class, goal)).isEqualTo("Real");
    }

    @Test
    void theActivityLogHoldsOnlyIdsAndTheNewStatusOfAGoal() throws Exception {
        long goal = createGoal(admin, product, "title", "Secret launch plan", "description", "Very private");
        send(admin, put("/api/goals/{id}", goal), body("title", "Secret launch plan 2", "status", "ARCHIVED",
                "description", "Even more private")).andExpect(status().isOk());
        send(admin, delete("/api/goals/{id}", goal), null).andExpect(status().isNoContent());

        List<String> details = jdbc.queryForList(
                "SELECT detail FROM activity_log WHERE action LIKE 'GOAL%' ORDER BY id", String.class);
        assertThat(details).containsExactly("goal 1, product 1, status ACTIVE", "goal 1",
                "goal 1, status ARCHIVED", "goal 1");
    }

    @Test
    void everyGoalEndpointNeedsALogin() throws Exception {
        assertError(mockMvc.perform(get("/api/products/1/goals")), 401, "E003", "/api/products/1/goals");
        assertError(mockMvc.perform(get("/api/goals/1")), 401, "E003", "/api/goals/1");
        assertError(mockMvc.perform(get("/api/goals/mine")), 401, "E003", "/api/goals/mine");
    }

    // ---- listing ----

    @Test
    void goalsAreListedInPagesWithMetadata() throws Exception {
        for (int i = 1; i <= 5; i++) {
            createGoal(admin, product, "title", "Goal " + i);
        }

        // The newest goal comes first by default.
        assertTitles(admin, "/api/products/1/goals", "Goal 5", "Goal 4", "Goal 3", "Goal 2", "Goal 1");
        read(admin, "/api/products/1/goals?page=1&size=2").andExpect(status().isOk())
                .andExpect(jsonPath("$.metadata.currentPage").value(1))
                .andExpect(jsonPath("$.metadata.pageSize").value(2))
                .andExpect(jsonPath("$.metadata.totalPages").value(3))
                .andExpect(jsonPath("$.metadata.totalItems").value(5))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].title").value("Goal 3"));
        assertTitles(admin, "/api/products/1/goals?page=2&size=2", "Goal 1");
        assertTitles(admin, "/api/products/1/goals?page=9&size=2");
        read(admin, "/api/products/1/goals?size=100").andExpect(jsonPath("$.metadata.pageSize").value(100));
        read(admin, "/api/products/1/goals").andExpect(jsonPath("$.metadata.pageSize").value(10))
                .andExpect(jsonPath("$.metadata.currentPage").value(0));

        assertError(read(admin, "/api/products/1/goals?size=101"), 400, "E019", "/api/products/1/goals");
        assertError(read(admin, "/api/products/1/goals?size=0"), 400, "E019", "/api/products/1/goals");
        assertError(read(admin, "/api/products/1/goals?page=-1"), 400, "E018", "/api/products/1/goals");
    }

    @Test
    void goalsCanBeSortedByTheWhitelistedFieldsOnly() throws Exception {
        createGoal(admin, product, "title", "beta", "dueDate", "2030-03-01");
        createGoal(admin, product, "title", "Alpha");
        createGoal(admin, product, "title", "gamma", "dueDate", "2030-01-01");
        createGoal(admin, product, "title", "Delta", "dueDate", "2030-02-01");

        // Case does not matter for titles.
        assertTitles(admin, "/api/products/1/goals?sort=title&direction=asc", "Alpha", "beta", "Delta", "gamma");
        assertTitles(admin, "/api/products/1/goals?sort=title&direction=DESC", "gamma", "Delta", "beta", "Alpha");
        // Goals without a due date come last in both directions.
        assertTitles(admin, "/api/products/1/goals?sort=dueDate&direction=asc", "gamma", "Delta", "beta", "Alpha");
        assertTitles(admin, "/api/products/1/goals?sort=dueDate&direction=desc", "beta", "Delta", "gamma", "Alpha");
        assertTitles(admin, "/api/products/1/goals?sort=createdOn&direction=asc", "beta", "Alpha", "gamma", "Delta");
        assertTitles(admin, "/api/products/1/goals?sort=createdOn", "Delta", "gamma", "Alpha", "beta");

        String path = "/api/products/1/goals";
        assertError(read(admin, path + "?sort=ownerUserId"), 400, "E046", path);
        assertError(read(admin, path + "?sort=title;drop"), 400, "E046", path);
        assertError(read(admin, path + "?sort=id"), 400, "E046", path);
        assertError(read(admin, path + "?direction=sideways"), 400, "E040", path);
        read(admin, path + "?status=FINISHED").andExpect(status().isBadRequest());
        read(admin, path + "?health=GREAT").andExpect(status().isBadRequest());
    }

    @Test
    void goalsAreFilteredByStatusOwnerAndHealthAndTheFiltersCombine() throws Exception {
        long jane = addUser("jane@example.com", "MEMBER", 1);
        createGoal(admin, product, "title", "Active of jane", "ownerId", jane);
        createGoal(admin, product, "title", "Active of admin", "ownerId", adminId);
        createGoal(admin, product, "title", "Archived of jane", "ownerId", jane, "status", "ARCHIVED");
        createGoal(admin, product, "title", "Achieved", "status", "ACHIEVED");
        createGoal(admin, product, "title", "Overdue of jane", "ownerId", jane, "dueDate", day(-2));

        assertTitles(admin, "/api/products/1/goals?status=ACTIVE&sort=title&direction=asc", "Active of admin",
                "Active of jane", "Overdue of jane");
        assertTitles(admin, "/api/products/1/goals?status=ARCHIVED", "Archived of jane");
        assertTitles(admin, "/api/products/1/goals?ownerId=" + jane + "&sort=title&direction=asc",
                "Active of jane", "Archived of jane", "Overdue of jane");
        assertTitles(admin, "/api/products/1/goals?ownerId=" + jane + "&status=ACTIVE&sort=title&direction=asc",
                "Active of jane", "Overdue of jane");
        assertTitles(admin, "/api/products/1/goals?health=OVERDUE", "Overdue of jane");
        assertTitles(admin, "/api/products/1/goals?health=ACHIEVED", "Achieved");
        assertTitles(admin, "/api/products/1/goals?health=AT_RISK");
        assertTitles(admin, "/api/products/1/goals?ownerId=" + adminId + "&health=OVERDUE");
        assertTitles(admin, "/api/products/1/goals?ownerId=9999");
    }

    @Test
    void theHealthFilterPagesTheMatchingGoalsAndCountsThemAll() throws Exception {
        for (int i = 1; i <= 5; i++) {
            createGoal(admin, product, "title", "Late " + i, "dueDate", day(-i));
        }
        createGoal(admin, product, "title", "Fine");

        assertTitles(admin, "/api/products/1/goals?health=OVERDUE&sort=title&direction=asc&size=2",
                "Late 1", "Late 2");
        read(admin, "/api/products/1/goals?health=OVERDUE&sort=title&direction=asc&size=2&page=1")
                .andExpect(jsonPath("$.data[0].title").value("Late 3"))
                .andExpect(jsonPath("$.data[1].title").value("Late 4"))
                .andExpect(jsonPath("$.metadata.currentPage").value(1))
                .andExpect(jsonPath("$.metadata.pageSize").value(2))
                .andExpect(jsonPath("$.metadata.totalPages").value(3))
                .andExpect(jsonPath("$.metadata.totalItems").value(5));
        assertTitles(admin, "/api/products/1/goals?health=OVERDUE&sort=title&direction=asc&size=2&page=2", "Late 5");
        assertTitles(admin, "/api/products/1/goals?health=OVERDUE&size=2&page=7");
    }

    @Test
    void mineListsTheActiveGoalsOfTheCallerAcrossProductsOnly() throws Exception {
        long jane = addUser("jane@example.com", "MEMBER", 1);
        MockHttpSession janeSession = logIn("jane@example.com");
        long web = createProduct(admin, "Web App");
        createGoal(admin, product, "title", "Mobile goal", "ownerId", jane);
        createGoal(admin, web, "title", "Web goal", "ownerId", jane);
        createGoal(admin, web, "title", "Archived goal", "ownerId", jane, "status", "ARCHIVED");
        createGoal(admin, web, "title", "Achieved goal", "ownerId", jane, "status", "ACHIEVED");
        createGoal(admin, web, "title", "Admin goal", "ownerId", adminId);
        createGoal(admin, web, "title", "Nobody's goal");
        MockHttpSession otherAdmin = signUp("other@example.com", "Other");
        long theirProduct = createProduct(otherAdmin, "Theirs");
        createGoal(otherAdmin, theirProduct, "title", "Their goal", "ownerId", userId("other@example.com"));

        assertTitles(janeSession, "/api/goals/mine", "Web goal", "Mobile goal");
        assertTitles(janeSession, "/api/goals/mine?sort=title&direction=asc", "Mobile goal", "Web goal");
        read(janeSession, "/api/goals/mine?size=1&page=1").andExpect(jsonPath("$.metadata.totalItems").value(2))
                .andExpect(jsonPath("$.metadata.totalPages").value(2))
                .andExpect(jsonPath("$.data[0].title").value("Mobile goal"));
        assertTitles(admin, "/api/goals/mine", "Admin goal");
        assertTitles(otherAdmin, "/api/goals/mine", "Their goal");
        assertError(read(janeSession, "/api/goals/mine?sort=status"), 400, "E046", "/api/goals/mine");
        assertError(read(janeSession, "/api/goals/mine?size=500"), 400, "E019", "/api/goals/mine");
    }

    // ---- progress and health ----

    @Test
    void progressCountsTheTasksOfTheGoalAndNothingElse() throws Exception {
        long mixed = createGoal(admin, product, "title", "Mixed");
        long empty = createGoal(admin, product, "title", "Empty");
        long third = createGoal(admin, product, "title", "Third");
        long other = createGoal(admin, product, "title", "Other");
        insertTask(product, mixed, "DONE", null, false);
        insertTask(product, mixed, "DONE", day(-9), false);
        insertTask(product, mixed, "IN_PROGRESS", null, false);
        insertTask(product, mixed, "IN_REVIEW", day(5), false);
        insertTask(product, mixed, "TODO", day(-1), false);
        insertTask(product, mixed, "TODO", day(0), false);
        // Deleted tasks are not counted, whatever their status.
        insertTask(product, mixed, "DONE", null, true);
        insertTask(product, mixed, "TODO", day(-4), true);
        insertTask(product, third, "DONE", null, false);
        insertTask(product, third, "TODO", null, false);
        insertTask(product, third, "TODO", null, false);
        insertTask(product, other, "IN_PROGRESS", null, false);
        insertTask(product, null, "DONE", null, false);

        read(admin, "/api/goals/" + mixed).andExpect(jsonPath("$.data.progress.totalTasks").value(6))
                .andExpect(jsonPath("$.data.progress.doneTasks").value(2))
                .andExpect(jsonPath("$.data.progress.inProgressTasks").value(2))
                .andExpect(jsonPath("$.data.progress.overdueTasks").value(1))
                .andExpect(jsonPath("$.data.progress.percent").value(33));
        read(admin, "/api/goals/" + empty).andExpect(jsonPath("$.data.progress.totalTasks").value(0))
                .andExpect(jsonPath("$.data.progress.doneTasks").value(0))
                .andExpect(jsonPath("$.data.progress.inProgressTasks").value(0))
                .andExpect(jsonPath("$.data.progress.overdueTasks").value(0))
                .andExpect(jsonPath("$.data.progress.percent").value(0));
        read(admin, "/api/goals/" + third).andExpect(jsonPath("$.data.progress.totalTasks").value(3))
                .andExpect(jsonPath("$.data.progress.percent").value(33));

        // The same numbers, in one page.
        JsonNode page = json(read(admin, "/api/products/1/goals?sort=title&direction=asc").andExpect(status().isOk()))
                .path("data");
        assertThat(page.get(0).path("title").asString()).isEqualTo("Empty");
        assertThat(page.get(0).path("progress").path("totalTasks").asInt()).isZero();
        assertThat(page.get(1).path("progress").path("totalTasks").asInt()).isEqualTo(6);
        assertThat(page.get(1).path("progress").path("percent").asInt()).isEqualTo(33);
        assertThat(page.get(2).path("title").asString()).isEqualTo("Other");
        assertThat(page.get(2).path("progress").path("inProgressTasks").asInt()).isEqualTo(1);
        assertThat(page.get(3).path("progress").path("totalTasks").asInt()).isEqualTo(3);
    }

    @Test
    void aGoalWhoseTasksAreAllDoneIsHundredPercent() throws Exception {
        long goal = createGoal(admin, product, "title", "Finished work", "dueDate", day(-3));
        insertTask(product, goal, "DONE", day(-5), false);
        insertTask(product, goal, "DONE", null, false);

        read(admin, "/api/goals/" + goal).andExpect(jsonPath("$.data.progress.percent").value(100))
                .andExpect(jsonPath("$.data.progress.overdueTasks").value(0))
                .andExpect(jsonPath("$.data.health").value("ON_TRACK"));
    }

    @Test
    void everyHealthValueIsReportedThroughTheApi() throws Exception {
        createGoal(admin, product, "title", "achieved", "status", "ACHIEVED", "dueDate", day(-10));
        createGoal(admin, product, "title", "archived", "status", "ARCHIVED", "dueDate", day(-10));
        createGoal(admin, product, "title", "overdue", "dueDate", day(-1));
        createGoal(admin, product, "title", "at risk", "dueDate", day(7));
        long overdueTask = createGoal(admin, product, "title", "late task", "startDate", day(-3), "dueDate", day(90));
        insertTask(product, overdueTask, "TODO", day(-1), false);
        createGoal(admin, product, "title", "not started");
        createGoal(admin, product, "title", "later start", "startDate", day(2), "dueDate", day(90));
        createGoal(admin, product, "title", "on track", "startDate", day(-1), "dueDate", day(8));
        createGoal(admin, product, "title", "due today", "startDate", day(-5), "dueDate", day(0));

        Map<String, String> health = healthByTitle("/api/products/1/goals?size=100");

        assertThat(health).containsEntry("achieved", "ACHIEVED")
                .containsEntry("archived", "ARCHIVED")
                .containsEntry("overdue", "OVERDUE")
                .containsEntry("at risk", "AT_RISK")
                .containsEntry("late task", "AT_RISK")
                .containsEntry("not started", "NOT_STARTED")
                .containsEntry("later start", "NOT_STARTED")
                .containsEntry("on track", "ON_TRACK")
                // Due today with nothing done is at risk, not overdue.
                .containsEntry("due today", "AT_RISK");
    }

    // ---- linking tasks ----

    @Test
    void aTaskIsLinkedWhenItIsCreatedOrUpdatedAndUnlinkedWithNull() throws Exception {
        long goal = createGoal(admin, product, "title", "Ship version 1");
        long other = createGoal(admin, product, "title", "Ship version 2");

        long task = createdId(send(admin, post("/api/products/{id}/tasks", product),
                body("title", "Build it", "goalId", goal)));
        read(admin, "/api/tasks/" + task).andExpect(jsonPath("$.data.goal.id").value(goal))
                .andExpect(jsonPath("$.data.goal.title").value("Ship version 1"));

        // Moving it to another goal.
        send(admin, put("/api/tasks/{id}", task), body("title", "Build it", "priority", "LOW", "goalId", other))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.goal.id").value(other))
                .andExpect(jsonPath("$.data.goal.title").value("Ship version 2"));
        read(admin, "/api/goals/" + goal).andExpect(jsonPath("$.data.progress.totalTasks").value(0));
        read(admin, "/api/goals/" + other).andExpect(jsonPath("$.data.progress.totalTasks").value(1));

        // Leaving the goal out unlinks.
        send(admin, put("/api/tasks/{id}", task), body("title", "Build it", "priority", "LOW"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.goal").value(nullValue()));
        read(admin, "/api/goals/" + other).andExpect(jsonPath("$.data.progress.totalTasks").value(0));

        // A task without a goal has none.
        long plain = createdId(send(admin, post("/api/products/{id}/tasks", product), body("title", "Plain")));
        read(admin, "/api/tasks/" + plain).andExpect(jsonPath("$.data.goal").value(nullValue()));

        assertThat(goalActions()).containsExactly("GOAL_CREATED", "GOAL_CREATED", "TASK_GOAL_CHANGED",
                "TASK_GOAL_CHANGED", "TASK_GOAL_CHANGED");
        assertThat(jdbc.queryForList("SELECT detail FROM activity_log WHERE action = 'TASK_GOAL_CHANGED' ORDER BY id",
                String.class)).containsExactly("task " + task + ", goal " + goal, "task " + task + ", goal " + other,
                "task " + task + ", goal none");
    }

    @Test
    void aTaskOnlyJoinsAGoalOfItsOwnProduct() throws Exception {
        long web = createProduct(admin, "Web App");
        long webGoal = createGoal(admin, web, "title", "Web goal");
        long task = createTask(admin, product, "title", "Mobile task");
        String createPath = "/api/products/" + product + "/tasks";
        String updatePath = "/api/tasks/" + task;
        List<String> before = goalSnapshot();

        assertError(send(admin, post(createPath), body("title", "New", "goalId", webGoal)), 400, "E044", createPath);
        assertError(send(admin, put(updatePath), body("title", "Mobile task", "priority", "LOW", "goalId", webGoal)),
                400, "E044", updatePath);

        assertThat(goalSnapshot()).isEqualTo(before);
        assertThat(count("tasks")).isEqualTo(1);
    }

    @Test
    void anArchivedGoalTakesNoNewTasksButKeepsAndLetsGoTheOnesItHas() throws Exception {
        long goal = createGoal(admin, product, "title", "Old plan");
        long kept = createTask(admin, product, "title", "Kept", "goalId", goal);
        long free = createTask(admin, product, "title", "Free");
        send(admin, put("/api/goals/{id}", goal), body("title", "Old plan", "status", "ARCHIVED"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.progress.totalTasks").value(1));
        String createPath = "/api/products/" + product + "/tasks";
        String freePath = "/api/tasks/" + free;

        assertError(send(admin, post(createPath), body("title", "New", "goalId", goal)), 409, "E045", createPath);
        assertError(send(admin, put(freePath), body("title", "Free", "priority", "LOW", "goalId", goal)),
                409, "E045", freePath);
        assertThat(count("tasks")).isEqualTo(2);

        // The task that was there before can still be edited with its link, and be taken off.
        send(admin, put("/api/tasks/{id}", kept), body("title", "Kept again", "priority", "LOW", "goalId", goal))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.goal.id").value(goal));
        read(admin, "/api/tasks/" + kept).andExpect(jsonPath("$.data.goal.title").value("Old plan"));
        send(admin, put("/api/tasks/{id}", kept), body("title", "Kept again", "priority", "LOW"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.goal").value(nullValue()));
    }

    @Test
    void anAchievedGoalStillTakesTasksAndKeepsThemLinked() throws Exception {
        long goal = createGoal(admin, product, "title", "Reached");
        long task = createTask(admin, product, "title", "Late idea");
        send(admin, put("/api/goals/{id}", goal), body("title", "Reached", "status", "ACHIEVED"))
                .andExpect(status().isOk());

        send(admin, put("/api/tasks/{id}", task), body("title", "Late idea", "priority", "LOW", "goalId", goal))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.goal.id").value(goal));

        assertThat(jdbc.queryForObject("SELECT goal_id FROM tasks WHERE id = ?", Long.class, task)).isEqualTo(goal);
    }

    @Test
    void settingAGoalToArchivedOrAchievedKeepsItsTasksLinked() throws Exception {
        long goal = createGoal(admin, product, "title", "Plan");
        createTask(admin, product, "title", "One", "goalId", goal);
        createTask(admin, product, "title", "Two", "goalId", goal);

        for (String newStatus : List.of("ARCHIVED", "ACHIEVED", "ACTIVE")) {
            send(admin, put("/api/goals/{id}", goal), body("title", "Plan", "status", newStatus))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.progress.totalTasks").value(2));
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tasks WHERE goal_id = ?", Integer.class, goal))
                    .isEqualTo(2);
        }
        assertThat(goalActions()).containsExactly("GOAL_CREATED", "TASK_GOAL_CHANGED", "TASK_GOAL_CHANGED",
                "GOAL_UPDATED", "GOAL_STATUS_CHANGED", "GOAL_UPDATED", "GOAL_STATUS_CHANGED", "GOAL_UPDATED",
                "GOAL_STATUS_CHANGED");
    }

    @Test
    void anUnchangedStatusLogsAnUpdateButNoStatusChange() throws Exception {
        long goal = createGoal(admin, product, "title", "Plan");

        send(admin, put("/api/goals/{id}", goal), body("title", "Plan renamed", "status", "ACTIVE"))
                .andExpect(status().isOk());

        assertThat(goalActions()).containsExactly("GOAL_CREATED", "GOAL_UPDATED");
    }

    @Test
    void deletingAGoalKeepsItsTasksAndUnlinksThem() throws Exception {
        long goal = createGoal(admin, product, "title", "Doomed");
        long kept = createGoal(admin, product, "title", "Kept");
        long one = createTask(admin, product, "title", "One", "goalId", goal, "status", "DONE");
        long two = createTask(admin, product, "title", "Two", "goalId", goal);
        long other = createTask(admin, product, "title", "Other", "goalId", kept);
        long plain = createTask(admin, product, "title", "Plain");
        insertTask(product, goal, "TODO", null, true);

        send(admin, delete("/api/goals/{id}", goal), null).andExpect(status().isNoContent());

        for (long task : List.of(one, two)) {
            read(admin, "/api/tasks/" + task).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.goal").value(nullValue()));
        }
        assertThat(jdbc.queryForList("SELECT id FROM tasks WHERE is_deleted = FALSE AND goal_id IS NULL ORDER BY id",
                Long.class)).containsExactly(one, two, plain);
        assertThat(jdbc.queryForObject("SELECT goal_id FROM tasks WHERE id = ?", Long.class, other)).isEqualTo(kept);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tasks WHERE is_deleted = FALSE", Integer.class))
                .isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT is_deleted FROM goals WHERE id = ?", Boolean.class, goal)).isTrue();
        assertThat(jdbc.queryForObject("SELECT is_deleted FROM goals WHERE id = ?", Boolean.class, kept)).isFalse();
        assertError(read(admin, "/api/goals/" + goal), 404, "E042", "/api/goals/" + goal);
        assertError(send(admin, delete("/api/goals/{id}", goal), null), 404, "E042", "/api/goals/" + goal);
        // A deleted goal cannot be linked any more.
        String path = "/api/tasks/" + plain;
        assertError(send(admin, put(path), body("title", "Plain", "priority", "LOW", "goalId", goal)), 404, "E042", path);
        read(admin, "/api/products/1/board").andExpect(jsonPath("$.metadata.itemCount").value(4));
    }

    @Test
    void deletingAProductDeletesItsGoalsAndLeavesOtherProductsAlone() throws Exception {
        long web = createProduct(admin, "Web App");
        long webGoal = createGoal(admin, web, "title", "Web goal");
        long mobileGoal = createGoal(admin, product, "title", "Mobile goal");
        createTask(admin, product, "title", "Linked", "goalId", mobileGoal);

        send(admin, delete("/api/products/{id}", product), null).andExpect(status().isNoContent());

        assertThat(jdbc.queryForList("SELECT id FROM goals WHERE is_deleted = FALSE", Long.class))
                .containsExactly(webGoal);
        assertError(read(admin, "/api/goals/" + mobileGoal), 404, "E042", "/api/goals/" + mobileGoal);
        read(admin, "/api/goals/" + webGoal).andExpect(status().isOk());
        assertError(read(admin, "/api/products/" + product + "/goals"), 404, "E012",
                "/api/products/" + product + "/goals");
    }

    // ---- tasks show their goal ----

    @Test
    void taskResponsesShowTheGoalInEveryView() throws Exception {
        long jane = addUser("jane@example.com", "MEMBER", 1);
        long goal = createGoal(admin, product, "title", "Ship version 1");
        long linked = createTask(admin, product, "title", "Linked", "goalId", goal, "assigneeId", jane);
        createTask(admin, product, "title", "Loose", "assigneeId", jane);
        MockHttpSession janeSession = logIn("jane@example.com");

        // The detail, the list, the board and the list of the caller's own tasks.
        read(admin, "/api/tasks/" + linked).andExpect(jsonPath("$.data.goal.id").value(goal))
                .andExpect(jsonPath("$.data.goal.title").value("Ship version 1"));
        assertThat(fieldNames(json(read(admin, "/api/tasks/" + linked)).path("data").path("goal")))
                .containsExactly("id", "title");
        read(admin, "/api/products/1/tasks?sort=createdOn&direction=asc")
                .andExpect(jsonPath("$.data[0].goal.id").value(goal))
                .andExpect(jsonPath("$.data[0].goal.title").value("Ship version 1"))
                .andExpect(jsonPath("$.data[1].goal").value(nullValue()));
        read(admin, "/api/products/1/board").andExpect(jsonPath("$.data.columns.TODO[0].goal.id").value(goal))
                .andExpect(jsonPath("$.data.columns.TODO[0].goal.title").value("Ship version 1"))
                .andExpect(jsonPath("$.data.columns.TODO[1].goal").value(nullValue()));
        read(janeSession, "/api/tasks/mine?sort=createdOn&direction=asc")
                .andExpect(jsonPath("$.data[0].goal.title").value("Ship version 1"))
                .andExpect(jsonPath("$.data[1].goal").value(nullValue()));
        // A renamed goal shows its new title everywhere.
        send(admin, put("/api/goals/{id}", goal), body("title", "Ship it", "status", "ACTIVE"))
                .andExpect(status().isOk());
        read(admin, "/api/tasks/" + linked).andExpect(jsonPath("$.data.goal.title").value("Ship it"));
    }

    @Test
    void theTaskListAndTheBoardCanBeFilteredByGoal() throws Exception {
        long jane = addUser("jane@example.com", "MEMBER", 1);
        MockHttpSession janeSession = logIn("jane@example.com");
        long goal = createGoal(admin, product, "title", "Goal A");
        long other = createGoal(admin, product, "title", "Goal B");
        createTask(admin, product, "title", "A todo", "goalId", goal, "assigneeId", jane);
        createTask(admin, product, "title", "A done", "goalId", goal, "status", "DONE");
        createTask(admin, product, "title", "B todo", "goalId", other, "assigneeId", jane);
        createTask(admin, product, "title", "Loose");

        assertTitles(admin, "/api/products/1/tasks?goalId=" + goal + "&sort=createdOn&direction=asc",
                "A todo", "A done");
        assertTitles(admin, "/api/products/1/tasks?goalId=" + other, "B todo");
        assertTitles(admin, "/api/products/1/tasks?goalId=" + goal + "&status=DONE", "A done");
        assertTitles(admin, "/api/products/1/tasks?goalId=9999");
        assertTitles(janeSession, "/api/tasks/mine?goalId=" + goal, "A todo");
        read(admin, "/api/products/1/tasks?goalId=" + goal).andExpect(jsonPath("$.metadata.totalItems").value(2));
        read(admin, "/api/products/1/board?goalId=" + goal).andExpect(status().isOk())
                .andExpect(jsonPath("$.metadata.itemCount").value(2))
                .andExpect(jsonPath("$.data.columns.TODO.length()").value(1))
                .andExpect(jsonPath("$.data.columns.TODO[0].title").value("A todo"))
                .andExpect(jsonPath("$.data.columns.DONE.length()").value(1))
                .andExpect(jsonPath("$.data.columns.DONE[0].title").value("A done"));
        read(admin, "/api/products/1/board?goalId=9999").andExpect(jsonPath("$.metadata.itemCount").value(0));
        read(admin, "/api/products/1/board").andExpect(jsonPath("$.metadata.itemCount").value(4));
        read(admin, "/api/products/1/tasks?goalId=abc").andExpect(status().isBadRequest());
    }

    // ---- permissions ----

    @Test
    void membersReadGoalsButCannotChangeThem() throws Exception {
        long jane = addUser("jane@example.com", "MEMBER", 1);
        MockHttpSession janeSession = logIn("jane@example.com");
        long goal = createGoal(admin, product, "title", "Ship version 1", "ownerId", jane);
        createTask(admin, product, "title", "Linked", "goalId", goal);

        read(janeSession, "/api/products/1/goals").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("Ship version 1"));
        read(janeSession, "/api/goals/" + goal).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.progress.totalTasks").value(1));
        read(janeSession, "/api/goals/mine").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("Ship version 1"));

        List<String> before = goalSnapshot();
        assertForbidden(send(janeSession, post("/api/products/{id}/goals", product), body("title", "Mine")),
                "/api/products/1/goals");
        assertForbidden(send(janeSession, put("/api/goals/{id}", goal), body("title", "Mine", "status", "ACTIVE")),
                "/api/goals/" + goal);
        assertForbidden(send(janeSession, put("/api/goals/{id}", goal), body("title", "Ship version 1",
                "status", "ARCHIVED", "ownerId", jane)), "/api/goals/" + goal);
        assertForbidden(send(janeSession, delete("/api/goals/{id}", goal), null), "/api/goals/" + goal);
        assertThat(goalSnapshot()).isEqualTo(before);
    }

    @Test
    void membersLinkAndUnlinkOnlyTheTasksTheyMayEdit() throws Exception {
        long jane = addUser("jane@example.com", "MEMBER", 1);
        MockHttpSession janeSession = logIn("jane@example.com");
        long goal = createGoal(admin, product, "title", "Ship version 1");
        long assigned = createTask(admin, product, "title", "Assigned to jane", "assigneeId", jane);
        long strangers = createTask(admin, product, "title", "Not for jane");
        long linked = createTask(admin, product, "title", "Linked", "goalId", goal);

        // A task assigned to the member: linking and unlinking work.
        send(janeSession, put("/api/tasks/{id}", assigned), body("title", "Assigned to jane", "priority", "LOW",
                "assigneeId", jane, "goalId", goal)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.goal.id").value(goal));
        send(janeSession, put("/api/tasks/{id}", assigned), body("title", "Assigned to jane", "priority", "LOW",
                "assigneeId", jane)).andExpect(status().isOk()).andExpect(jsonPath("$.data.goal").value(nullValue()));
        // A task of somebody else: neither way works.
        List<String> before = goalSnapshot();
        assertForbidden(send(janeSession, put("/api/tasks/{id}", strangers), body("title", "Not for jane",
                "priority", "LOW", "goalId", goal)), "/api/tasks/" + strangers);
        assertForbidden(send(janeSession, put("/api/tasks/{id}", linked), body("title", "Linked", "priority", "LOW")),
                "/api/tasks/" + linked);
        assertThat(goalSnapshot()).isEqualTo(before);
        // A member creates a task of their own on a goal.
        long own = createdId(send(janeSession, post("/api/products/{id}/tasks", product),
                body("title", "Own", "goalId", goal)));
        read(janeSession, "/api/tasks/" + own).andExpect(jsonPath("$.data.goal.id").value(goal));
    }

    @Test
    void leadsCreateChangeAndDeleteGoalsLikeAdministrators() throws Exception {
        addUser("lead@example.com", "LEAD", 1);
        MockHttpSession lead = logIn("lead@example.com");

        long goal = createGoal(lead, product, "title", "Lead goal");
        send(lead, put("/api/goals/{id}", goal), body("title", "Lead goal 2", "status", "ACHIEVED"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("ACHIEVED"));
        send(lead, delete("/api/goals/{id}", goal), null).andExpect(status().isNoContent());

        assertThat(goalActions()).containsExactly("GOAL_CREATED", "GOAL_UPDATED", "GOAL_STATUS_CHANGED",
                "GOAL_DELETED");
    }

    // ---- other organizations ----

    @Test
    void anotherOrganizationsDataIsNeverFoundAndNeverChanged() throws Exception {
        long goal = createGoal(admin, product, "title", "Ours");
        long task = createTask(admin, product, "title", "Our task", "goalId", goal);
        MockHttpSession otherAdmin = signUp("other@example.com", "Other");
        long theirProduct = createProduct(otherAdmin, "Theirs");
        long theirGoal = createGoal(otherAdmin, theirProduct, "title", "Theirs");
        long theirTask = createTask(otherAdmin, theirProduct, "title", "Their task", "goalId", theirGoal);
        List<String> before = goalSnapshot();

        // Our goal as seen by them.
        assertError(read(otherAdmin, "/api/goals/" + goal), 404, "E042", "/api/goals/" + goal);
        assertError(send(otherAdmin, put("/api/goals/{id}", goal), body("title", "Taken", "status", "ARCHIVED")),
                404, "E042", "/api/goals/" + goal);
        assertError(send(otherAdmin, delete("/api/goals/{id}", goal), null), 404, "E042", "/api/goals/" + goal);
        // Our product.
        String goals = "/api/products/" + product + "/goals";
        assertError(read(otherAdmin, goals), 404, "E012", goals);
        assertError(send(otherAdmin, post(goals), body("title", "Planted")), 404, "E012", goals);
        // Linking across organizations, in both directions.
        String ownTaskPath = "/api/tasks/" + theirTask;
        assertError(send(otherAdmin, put(ownTaskPath), body("title", "Their task", "priority", "LOW", "goalId", goal)),
                404, "E042", ownTaskPath);
        String theirs = "/api/products/" + theirProduct + "/tasks";
        assertError(send(otherAdmin, post(theirs), body("title", "New", "goalId", goal)), 404, "E042", theirs);
        String taskPath = "/api/tasks/" + task;
        assertError(send(otherAdmin, put(taskPath), body("title", "Our task", "priority", "LOW", "goalId", theirGoal)),
                404, "E036", taskPath);
        // Filters never reach across, and the lists of the other organization stay its own.
        assertTitles(otherAdmin, "/api/products/" + theirProduct + "/tasks?goalId=" + goal);
        assertTitles(otherAdmin, "/api/goals/mine");
        assertTitles(otherAdmin, "/api/products/" + theirProduct + "/goals", "Theirs");
        read(otherAdmin, "/api/products/" + theirProduct + "/board?goalId=" + goal)
                .andExpect(jsonPath("$.metadata.itemCount").value(0));
        assertTitles(otherAdmin, "/api/products/" + theirProduct + "/goals?ownerId=" + adminId);
        assertTitles(otherAdmin, "/api/products/" + theirProduct + "/goals?health=NOT_STARTED", "Theirs");

        assertThat(goalSnapshot()).isEqualTo(before);
        read(admin, "/api/goals/" + goal).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.progress.totalTasks").value(1));
    }

    // ---- owners ----

    @Test
    void theOwnerMustBeAnActiveMemberOfTheOrganization() throws Exception {
        long jane = addUser("jane@example.com", "MEMBER", 1);
        long kim = addUser("kim@example.com", "MEMBER", 1);
        jdbc.update("UPDATE org_members SET is_active = FALSE WHERE user_id = ?", kim);
        signUp("other@example.com", "Other");
        long stranger = userId("other@example.com");
        String path = "/api/products/" + product + "/goals";
        long goal = createGoal(admin, product, "title", "Plan", "ownerId", jane);
        String update = "/api/goals/" + goal;
        List<String> before = goalSnapshot();

        assertError(send(admin, post(path), body("title", "New", "ownerId", kim)), 400, "E043", path);
        assertError(send(admin, post(path), body("title", "New", "ownerId", stranger)), 400, "E043", path);
        assertError(send(admin, post(path), body("title", "New", "ownerId", 9999)), 400, "E043", path);
        assertError(send(admin, put(update), body("title", "Plan", "status", "ACTIVE", "ownerId", kim)),
                400, "E043", update);
        assertError(send(admin, put(update), body("title", "Plan", "status", "ACTIVE", "ownerId", stranger)),
                400, "E043", update);

        assertThat(goalSnapshot()).isEqualTo(before);
    }

    @Test
    void aDeactivatedCurrentOwnerDoesNotBlockOtherEditsButCannotBeChosenAgain() throws Exception {
        long jane = addUser("jane@example.com", "MEMBER", 1);
        long kim = addUser("kim@example.com", "MEMBER", 1);
        long goal = createGoal(admin, product, "title", "Plan", "ownerId", jane);
        jdbc.update("UPDATE org_members SET is_active = FALSE WHERE user_id = ?", jane);
        jdbc.update("UPDATE org_members SET is_active = FALSE WHERE user_id = ?", kim);

        read(admin, "/api/goals/" + goal).andExpect(jsonPath("$.data.owner.id").value(jane))
                .andExpect(jsonPath("$.data.owner.name").value("jane"))
                .andExpect(jsonPath("$.data.owner.active").value(false));
        // Same owner: still fine.
        send(admin, put("/api/goals/{id}", goal), body("title", "Plan renamed", "status", "ARCHIVED", "ownerId", jane))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.title").value("Plan renamed"))
                .andExpect(jsonPath("$.data.owner.active").value(false));
        // Another deactivated person: refused.
        assertError(send(admin, put("/api/goals/{id}", goal), body("title", "Plan", "status", "ACTIVE",
                "ownerId", kim)), 400, "E043", "/api/goals/" + goal);
        // No owner at all: fine.
        send(admin, put("/api/goals/{id}", goal), body("title", "Plan", "status", "ACTIVE"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.owner").value(nullValue()));
    }

    @Test
    void anOwnerWhoLeftTheOrganizationShowsWithoutAName() throws Exception {
        long jane = addUser("jane@example.com", "MEMBER", 1);
        long goal = createGoal(admin, product, "title", "Plan", "ownerId", jane);
        jdbc.update("UPDATE org_members SET is_deleted = TRUE WHERE user_id = ?", jane);

        read(admin, "/api/goals/" + goal).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.owner.id").value(jane))
                .andExpect(jsonPath("$.data.owner.name").value(nullValue()))
                .andExpect(jsonPath("$.data.owner.active").value(false));
    }

    // ---- dashboard ----

    @Test
    void theSummaryCountsActiveAndAtRiskGoalsOfTheOrganizationOnly() throws Exception {
        // Active and at risk: due in three days with nothing done.
        createGoal(admin, product, "title", "Soon", "dueDate", day(3));
        // Active and on track.
        long fine = createGoal(admin, product, "title", "Fine", "startDate", day(-5), "dueDate", day(60));
        insertTask(product, fine, "DONE", null, false);
        // A deleted overdue task does not put a goal at risk.
        insertTask(product, fine, "TODO", day(-2), true);
        // Active and overdue: counts as active, but its health is OVERDUE, not AT_RISK.
        createGoal(admin, product, "title", "Late", "dueDate", day(-4));
        // Active and at risk because of an overdue task.
        long slipping = createGoal(admin, product, "title", "Slipping", "startDate", day(-5), "dueDate", day(60));
        insertTask(product, slipping, "IN_PROGRESS", day(-1), false);
        // Not active: achieved, archived and deleted goals count nowhere.
        createGoal(admin, product, "title", "Reached", "status", "ACHIEVED", "dueDate", day(1));
        createGoal(admin, product, "title", "Shelved", "status", "ARCHIVED", "dueDate", day(1));
        long deleted = createGoal(admin, product, "title", "Gone", "dueDate", day(1));
        send(admin, delete("/api/goals/{id}", deleted), null).andExpect(status().isNoContent());
        // Another organization has numbers of its own.
        MockHttpSession otherAdmin = signUp("other@example.com", "Other");
        long theirProduct = createProduct(otherAdmin, "Theirs");
        createGoal(otherAdmin, theirProduct, "title", "Their soon", "dueDate", day(2));
        createGoal(otherAdmin, theirProduct, "title", "Their other soon", "dueDate", day(2));
        createGoal(otherAdmin, theirProduct, "title", "Their calm", "startDate", day(-1), "dueDate", day(90));
        addUser("jane@example.com", "MEMBER", 1);

        for (MockHttpSession caller : List.of(admin, logIn("jane@example.com"))) {
            ResultActions summary = read(caller, "/api/dashboard/summary");

            summary.andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.activeGoals").value(4))
                    .andExpect(jsonPath("$.data.atRiskGoals").value(2));
            assertNothingInternal(summary);
        }
        read(otherAdmin, "/api/dashboard/summary")
                .andExpect(jsonPath("$.data.activeGoals").value(3))
                .andExpect(jsonPath("$.data.atRiskGoals").value(2));
    }

    @Test
    void anOrganizationWithoutGoalsHasZeroGoalCounts() throws Exception {
        read(admin, "/api/dashboard/summary").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.activeGoals").value(0))
                .andExpect(jsonPath("$.data.atRiskGoals").value(0));
    }

    // ---- queries ----

    @Test
    void aPageOfGoalsNeedsTheSameNumberOfQueriesWhateverItsSize() throws Exception {
        // The administrator owns some of the goals too, so that the list of the caller is not empty.
        List<Long> people = new ArrayList<>(List.of(adminId));
        for (int i = 0; i < 6; i++) {
            people.add(addUser("person" + i + "@example.com", "MEMBER", 1));
        }
        addGoalsWithTasks(2, people);
        String page = "/api/products/1/goals?size=100";
        String health = page + "&health=ON_TRACK";
        String mine = "/api/goals/mine?size=100";
        int smallPage = queriesFor(page);
        int smallHealth = queriesFor(health);
        int smallMine = queriesFor(mine);

        addGoalsWithTasks(40, people);

        assertThat(json(read(admin, page)).path("metadata").path("totalItems").asInt()).isEqualTo(42);
        assertThat(queriesFor(page)).as("page of goals").isEqualTo(smallPage);
        assertThat(queriesFor(health)).as("page filtered by health").isEqualTo(smallHealth);
        assertThat(queriesFor(mine)).as("goals of the caller").isEqualTo(smallMine);
        // Counting the tasks and finding the owners are one query each, besides the page and its count.
        assertThat(smallPage).isLessThanOrEqualTo(12);
    }

    @Test
    void aBoardNeedsTheSameNumberOfQueriesWhateverNumberOfGoalsItsTasksBelongTo() throws Exception {
        long first = createGoal(admin, product, "title", "First");
        for (int i = 0; i < 3; i++) {
            insertTask(product, first, "TODO", null, false);
        }
        int oneGoal = queriesFor("/api/products/1/board");
        int listOneGoal = queriesFor("/api/products/1/tasks?size=100");

        for (int i = 0; i < 30; i++) {
            long goal = createGoal(admin, product, "title", "Goal " + i);
            insertTask(product, goal, i % 2 == 0 ? "DONE" : "IN_PROGRESS", null, false);
        }

        assertThat(json(read(admin, "/api/products/1/board")).path("metadata").path("itemCount").asInt())
                .isEqualTo(33);
        assertThat(queriesFor("/api/products/1/board")).as("board").isEqualTo(oneGoal);
        assertThat(queriesFor("/api/products/1/tasks?size=100")).as("task list").isEqualTo(listOneGoal);
        assertThat(queriesFor("/api/products/1/board?goalId=" + first)).as("board of one goal")
                .isLessThanOrEqualTo(oneGoal);
    }

    // ---- documentation ----

    @Test
    void everyGoalEndpointIsDocumentedWithExamples() throws Exception {
        ResultActions docs = mockMvc.perform(get("/api/v3/api-docs")).andExpect(status().isOk());

        Map<String, List<String>> successes = Map.of(
                "/api/products/{productId}/goals", List.of("get:200", "post:201"),
                "/api/goals/{id}", List.of("get:200", "put:200"),
                "/api/goals/mine", List.of("get:200"),
                "/api/dashboard/summary", List.of("get:200"));
        for (var path : successes.entrySet()) {
            for (String operation : path.getValue()) {
                String[] parts = operation.split(":");
                docs.andExpect(jsonPath("$.paths['" + path.getKey() + "']." + parts[0] + ".responses['" + parts[1]
                        + "'].content['application/json'].examples").isNotEmpty());
            }
        }
        docs.andExpect(jsonPath("$.paths['/api/goals/{id}'].delete.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/goals/{id}'].delete.responses['200']").doesNotExist());
    }

    // ---- helpers ----

    private int queriesFor(String path) throws Exception {
        SessionFactory sessions = entityManagerFactory.unwrap(SessionFactory.class);
        sessions.getStatistics().clear();
        read(admin, path).andExpect(status().isOk());
        return (int) sessions.getStatistics().getPrepareStatementCount();
    }

    /** Goals of different owners, each with tasks of different statuses, made straight in the database. */
    private void addGoalsWithTasks(int count, List<Long> people) {
        for (int i = 0; i < count; i++) {
            long goal = jdbc.queryForObject("""
                    INSERT INTO goals (created_on, updated_on, is_active, is_deleted, product_id, title, status,
                                       owner_user_id, start_date, due_date)
                    VALUES (now(), now(), TRUE, FALSE, ?, ?, 'ACTIVE', ?, CAST(? AS DATE), CAST(? AS DATE))
                    RETURNING id""", Long.class, product, "Generated " + System.nanoTime() + "-" + i,
                    people.get(i % people.size()), day(-3), day(60));
            insertTask(product, goal, "DONE", null, false);
            insertTask(product, goal, "IN_PROGRESS", null, false);
            insertTask(product, goal, "TODO", null, false);
        }
    }

    /** Inserts a task straight into the database. The due date is an ISO day or null. */
    private long insertTask(long productId, Long goalId, String status, String dueDate, boolean deleted) {
        return jdbc.queryForObject("""
                INSERT INTO tasks (created_on, updated_on, is_active, is_deleted, product_id, goal_id, title, status,
                                   priority, reporter_user_id, due_date, position)
                VALUES (now(), now(), TRUE, ?, ?, ?, 'Task', ?, 'LOW', ?, CAST(? AS DATE), 0)
                RETURNING id""", Long.class, deleted, productId, goalId, status, adminId, dueDate);
    }

    /** The day, counted from today in UTC, as the server counts it. */
    private static String day(int daysFromToday) {
        return LocalDate.now(ZoneOffset.UTC).plusDays(daysFromToday).toString();
    }

    private long createProduct(MockHttpSession session, String name) throws Exception {
        return createdId(send(session, post("/api/products"), body("name", name)));
    }

    /** Creates a goal from alternating field names and values; a null value leaves the field out. */
    private long createGoal(MockHttpSession session, long productId, Object... namesAndValues) throws Exception {
        return createdId(send(session, post("/api/products/{id}/goals", productId), body(namesAndValues)));
    }

    private long createTask(MockHttpSession session, long productId, Object... namesAndValues) throws Exception {
        return createdId(send(session, post("/api/products/{id}/tasks", productId), body(namesAndValues)));
    }

    private long createdId(ResultActions result) throws Exception {
        return json(result.andExpect(status().isCreated())).path("data").path("id").asLong();
    }

    private JsonNode json(ResultActions result) throws Exception {
        return jsonMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private static List<String> fieldNames(JsonNode node) {
        return new ArrayList<>(new TreeSet<>(node.propertyNames()));
    }

    private void assertTitles(MockHttpSession session, String path, String... titles) throws Exception {
        String json = read(session, path).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<String> found = new ArrayList<>();
        jsonMapper.readTree(json).path("data").forEach(item -> found.add(item.path("title").asString()));
        assertThat(found).as(path).containsExactly(titles);
    }

    private Map<String, String> healthByTitle(String path) throws Exception {
        Map<String, String> found = new java.util.HashMap<>();
        json(read(admin, path).andExpect(status().isOk())).path("data")
                .forEach(goal -> found.put(goal.path("title").asString(), goal.path("health").asString()));
        return found;
    }

    /** Everything stored for goals, tasks and their activity, to show that a refused request changed nothing. */
    private List<String> goalSnapshot() {
        List<String> rows = new ArrayList<>();
        for (String table : List.of("goals", "tasks", "activity_log")) {
            rows.addAll(jdbc.queryForList("SELECT CAST(t AS TEXT) FROM " + table + " t ORDER BY id", String.class));
        }
        return rows;
    }

    private List<String> goalActions() {
        return jdbc.queryForList("SELECT action FROM activity_log WHERE action LIKE 'GOAL%' "
                + "OR action = 'TASK_GOAL_CHANGED' ORDER BY id", String.class);
    }
}
