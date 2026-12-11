package dev.agentworkshq.os.projects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.agentworkshq.os.ApiTestSupport;
import dev.agentworkshq.os.TestcontainersConfiguration;
import dev.agentworkshq.os.projects.service.DashboardService;
import dev.agentworkshq.os.projects.service.GoalService;
import jakarta.persistence.EntityManagerFactory;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

/** Limits on what the goal queries read, product names in goal lists and requests that run at the same time. */
@SpringBootTest(properties = {"management.health.mail.enabled=false",
        "spring.jpa.properties.hibernate.generate_statistics=true"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class GoalBoundsApiTest extends ApiTestSupport {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private MockHttpSession admin;
    private long adminId;
    private long product;

    @BeforeEach
    void organizationWithAProduct() throws Exception {
        admin = signUp("admin@example.com", "Acme");
        adminId = userId("admin@example.com");
        product = createdId(send(admin, post("/api/products"), body("name", "Mobile App")));
    }

    // ---- the health filter reads a bounded number of goals ----

    @Test
    void theHealthFilterReadsAtMostTheLimitAndSaysWhenItDidNotSeeEveryGoal() throws Exception {
        insertOverdueGoals(GoalService.HEALTH_FILTER_LIMIT);

        read(admin, "/api/products/" + product + "/goals?health=OVERDUE&size=100")
                .andExpect(jsonPath("$.metadata.totalItems").value(GoalService.HEALTH_FILTER_LIMIT))
                .andExpect(jsonPath("$.metadata.healthFilterTruncated").value(false));

        insertOverdueGoals(2);

        read(admin, "/api/products/" + product + "/goals?health=OVERDUE&size=100")
                .andExpect(jsonPath("$.metadata.totalItems").value(GoalService.HEALTH_FILTER_LIMIT))
                .andExpect(jsonPath("$.metadata.healthFilterTruncated").value(true))
                .andExpect(jsonPath("$.data.length()").value(100));
        // Without a health filter nothing is cut and nothing is reported as cut.
        read(admin, "/api/products/" + product + "/goals?size=100")
                .andExpect(jsonPath("$.metadata.totalItems").value(GoalService.HEALTH_FILTER_LIMIT + 2))
                .andExpect(jsonPath("$.metadata.healthFilterTruncated").value(false));
    }

    @Test
    void theHealthFilterAndTheHealthShownInTheListAgreeOnMixedData() throws Exception {
        List<String> titles = new ArrayList<>();
        long late = goal("late task", "ACTIVE", day(-3), day(90));
        task(late, "TODO", day(-1));
        goal("achieved", "ACHIEVED", null, day(-10));
        goal("archived", "ARCHIVED", null, day(-10));
        goal("overdue", "ACTIVE", null, day(-1));
        goal("at risk", "ACTIVE", null, day(7));
        goal("not started", "ACTIVE", null, null);
        goal("later start", "ACTIVE", day(2), day(90));
        long onTrack = goal("on track", "ACTIVE", day(-1), day(8));
        task(onTrack, "DONE", null);
        long half = goal("half done", "ACTIVE", day(-10), day(10));
        task(half, "DONE", null);
        task(half, "IN_PROGRESS", null);
        long deletedTasks = goal("only deleted tasks", "ACTIVE", day(-3), day(3));
        jdbc.update("UPDATE tasks SET is_deleted = TRUE WHERE id = ?", task(deletedTasks, "TODO", day(-2)));
        goal("due today", "ACTIVE", day(-5), day(0));

        Map<String, String> shown = new HashMap<>();
        json(read(admin, "/api/products/" + product + "/goals?size=100")).path("data")
                .forEach(item -> shown.put(item.path("title").asString(), item.path("health").asString()));
        assertThat(shown).hasSize(11);

        for (String health : List.of("ACHIEVED", "ARCHIVED", "OVERDUE", "AT_RISK", "NOT_STARTED", "ON_TRACK")) {
            titles.clear();
            json(read(admin, "/api/products/" + product + "/goals?size=100&health=" + health)).path("data")
                    .forEach(item -> titles.add(item.path("title").asString()));
            List<String> expected = shown.entrySet().stream().filter(entry -> entry.getValue().equals(health))
                    .map(Map.Entry::getKey).toList();
            assertThat(titles).as("goals filtered by " + health).containsExactlyInAnyOrderElementsOf(expected);
            // Each goal in the filtered list carries the same health as in the full list.
            json(read(admin, "/api/products/" + product + "/goals?size=100&health=" + health)).path("data")
                    .forEach(item -> assertThat(item.path("health").asString()).isEqualTo(health));
        }
        assertThat(shown.values()).contains("ACHIEVED", "ARCHIVED", "OVERDUE", "AT_RISK", "NOT_STARTED", "ON_TRACK");
    }

    @Test
    void theHealthFilterKeepsTheOrderOfTheListAndPages() throws Exception {
        for (int i = 1; i <= 5; i++) {
            goal("Late " + i, "ACTIVE", null, day(-i));
        }

        List<String> byTitle = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            json(read(admin, "/api/products/" + product
                    + "/goals?health=OVERDUE&sort=title&direction=desc&size=2&page=" + page)).path("data")
                    .forEach(item -> byTitle.add(item.path("title").asString()));
        }

        assertThat(byTitle).containsExactly("Late 5", "Late 4", "Late 3", "Late 2", "Late 1");
    }

    @Test
    void aHealthFilteredPageNeedsTheSameNumberOfQueriesWhateverTheNumberOfGoals() throws Exception {
        insertOverdueGoals(3);
        String path = "/api/products/" + product + "/goals?health=OVERDUE&size=100";
        int few = queriesFor(path);

        insertOverdueGoals(200);

        assertThat(queriesFor(path)).isEqualTo(few);
    }

    // ---- the dashboard reads a bounded number of goals ----

    @Test
    void theDashboardCountsAtMostTheLimitAndSaysWhenItDidNotSeeEveryGoal() throws Exception {
        insertOverdueGoals(DashboardService.GOAL_COUNT_LIMIT);

        read(admin, "/api/dashboard/summary")
                .andExpect(jsonPath("$.data.activeGoals").value(DashboardService.GOAL_COUNT_LIMIT))
                .andExpect(jsonPath("$.metadata.goalCountsTruncated").value(false));

        insertOverdueGoals(1);

        read(admin, "/api/dashboard/summary")
                .andExpect(jsonPath("$.data.activeGoals").value(DashboardService.GOAL_COUNT_LIMIT))
                .andExpect(jsonPath("$.metadata.goalCountsTruncated").value(true));
    }

    @Test
    void theDashboardCountsAtRiskGoalsLikeTheGoalList() throws Exception {
        goal("at risk", "ACTIVE", null, day(7));
        long onTrack = goal("on track", "ACTIVE", day(-1), day(8));
        task(onTrack, "DONE", null);
        long late = goal("late task", "ACTIVE", day(-3), day(90));
        task(late, "TODO", day(-1));
        goal("overdue", "ACTIVE", null, day(-1));
        goal("achieved", "ACHIEVED", null, day(-1));

        int atRiskInList = 0;
        for (JsonNode item : json(read(admin, "/api/products/" + product + "/goals?size=100")).path("data")) {
            atRiskInList += item.path("health").asString().equals("AT_RISK") ? 1 : 0;
        }

        read(admin, "/api/dashboard/summary").andExpect(jsonPath("$.data.activeGoals").value(4))
                .andExpect(jsonPath("$.data.atRiskGoals").value(atRiskInList))
                .andExpect(jsonPath("$.metadata.goalCountsTruncated").value(false));
        assertThat(atRiskInList).isEqualTo(2);
    }

    // ---- product names ----

    @Test
    void everyGoalResponseCarriesTheNameOfItsProduct() throws Exception {
        long web = createdId(send(admin, post("/api/products"), body("name", "Web App")));
        long first = createdId(send(admin, post("/api/products/{id}/goals", product), body("title", "One",
                "ownerId", adminId)));
        createdId(send(admin, post("/api/products/{id}/goals", web), body("title", "Two", "ownerId", adminId)));

        read(admin, "/api/goals/" + first).andExpect(jsonPath("$.data.productName").value("Mobile App"));
        read(admin, "/api/products/" + web + "/goals").andExpect(jsonPath("$.data[0].productName").value("Web App"));
        Map<String, String> names = new HashMap<>();
        json(read(admin, "/api/goals/mine")).path("data")
                .forEach(item -> names.put(item.path("title").asString(), item.path("productName").asString()));
        assertThat(names).containsEntry("One", "Mobile App").containsEntry("Two", "Web App");
        read(admin, "/api/products/" + web + "/goals?health=NOT_STARTED")
                .andExpect(jsonPath("$.data[0].productName").value("Web App"));
        send(admin, put("/api/goals/{id}", first), body("title", "One again", "status", "ACTIVE"))
                .andExpect(jsonPath("$.data.productName").value("Mobile App"));
    }

    @Test
    void productNamesAreReadInOneBatchWhateverTheNumberOfProducts() throws Exception {
        createdId(send(admin, post("/api/products/{id}/goals", product), body("title", "First", "ownerId", adminId)));
        String mine = "/api/goals/mine?size=100";
        int one = queriesFor(mine);

        for (int i = 0; i < 12; i++) {
            long other = createdId(send(admin, post("/api/products"), body("name", "Product " + i)));
            createdId(send(admin, post("/api/products/{id}/goals", other),
                    body("title", "Goal " + i, "ownerId", adminId)));
        }

        assertThat(json(read(admin, mine)).path("metadata").path("totalItems").asInt()).isEqualTo(13);
        assertThat(queriesFor(mine)).as("goals of the caller in 13 products").isEqualTo(one);
    }

    // ---- requests that run at the same time ----

    @Test
    void updatingATasksGoalWhileAGoalIsDeletedNeverFailsOrLeavesATaskOnADeletedGoal() throws Exception {
        for (int round = 0; round < 40; round++) {
            long current = goal("Current " + round, "ACTIVE", null, null);
            long target = goal("Target " + round, "ACTIVE", null, null);
            long task = task(current, "TODO", null);
            // Deleting the goal the task is on, or the goal it moves to.
            String deleted = round % 2 == 0 ? "/api/goals/" + current : "/api/goals/" + target;

            List<Integer> statuses = runTogether(
                    () -> send(admin, put("/api/tasks/{id}", task),
                            body("title", "Task", "priority", "LOW", "goalId", target)).andReturn().getResponse()
                            .getStatus(),
                    () -> send(admin, delete(deleted), null).andReturn().getResponse().getStatus());

            assertThat(statuses).as("round " + round).allMatch(code -> code == 200 || code == 204 || code == 404
                    || code == 409);
            assertThat(statuses.get(1)).as("delete in round " + round).isEqualTo(204);
            assertThat(jdbc.queryForObject("""
                    SELECT COUNT(*) FROM tasks t JOIN goals g ON g.id = t.goal_id
                    WHERE g.is_deleted = TRUE AND t.is_deleted = FALSE""", Integer.class))
                    .as("tasks on deleted goals after round " + round).isZero();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tasks WHERE id = ? AND is_deleted = FALSE",
                    Integer.class, task)).isEqualTo(1);
        }
    }

    @Test
    void deletingAGoalWhileItsTasksAreDeletedOrMovedNeverFails() throws Exception {
        for (int round = 0; round < 30; round++) {
            long goal = goal("Goal " + round, "ACTIVE", null, null);
            long first = task(goal, "TODO", null);
            long second = task(goal, "DONE", null);

            List<Integer> statuses = runTogether(
                    () -> send(admin, delete("/api/goals/" + goal), null).andReturn().getResponse().getStatus(),
                    () -> send(admin, delete("/api/tasks/" + first), null).andReturn().getResponse().getStatus(),
                    () -> send(admin, put("/api/tasks/{id}", second),
                            body("title", "Task", "priority", "LOW")).andReturn().getResponse().getStatus());

            assertThat(statuses).as("round " + round).allMatch(code -> code < 500);
            assertThat(jdbc.queryForObject("""
                    SELECT COUNT(*) FROM tasks t JOIN goals g ON g.id = t.goal_id
                    WHERE g.is_deleted = TRUE AND t.is_deleted = FALSE""", Integer.class)).isZero();
        }
    }

    @Test
    void deletingAProductWhileAGoalIsDeletedOrATaskIsUpdatedNeverFails() throws Exception {
        for (int round = 0; round < 30; round++) {
            long other = createdId(send(admin, post("/api/products"), body("name", "Temporary " + round)));
            long goal = createdId(send(admin, post("/api/products/{id}/goals", other), body("title", "Goal")));
            long task = createdId(send(admin, post("/api/products/{id}/tasks", other),
                    body("title", "Task", "goalId", goal)));

            List<Integer> statuses = runTogether(
                    () -> send(admin, delete("/api/products/" + other), null).andReturn().getResponse().getStatus(),
                    () -> send(admin, delete("/api/goals/" + goal), null).andReturn().getResponse().getStatus(),
                    () -> send(admin, put("/api/tasks/{id}", task),
                            body("title", "Task", "priority", "LOW", "goalId", goal)).andReturn().getResponse()
                            .getStatus());

            assertThat(statuses).as("round " + round).allMatch(code -> code < 500);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tasks WHERE product_id = ? AND is_deleted = FALSE",
                    Integer.class, other)).as("tasks left in the deleted product").isZero();
        }
    }

    /** Runs the calls on separate threads that start together, and returns the HTTP status of each. */
    private List<Integer> runTogether(Callable<Integer>... calls) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(calls.length);
        try {
            CyclicBarrier start = new CyclicBarrier(calls.length);
            List<Future<Integer>> futures = new ArrayList<>();
            for (Callable<Integer> call : calls) {
                futures.add(executor.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return call.call();
                }));
            }
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : futures) {
                statuses.add(future.get(30, TimeUnit.SECONDS));
            }
            return statuses;
        } finally {
            executor.shutdownNow();
        }
    }

    // ---- helpers ----

    private int queriesFor(String path) throws Exception {
        SessionFactory sessions = entityManagerFactory.unwrap(SessionFactory.class);
        sessions.getStatistics().clear();
        read(admin, path).andExpect(status().isOk());
        return (int) sessions.getStatistics().getPrepareStatementCount();
    }

    /** Active goals that are overdue, made straight in the database. */
    private void insertOverdueGoals(int count) {
        jdbc.update("""
                INSERT INTO goals (created_on, updated_on, is_active, is_deleted, product_id, title, status,
                                   owner_user_id, due_date)
                SELECT now(), now(), TRUE, FALSE, ?, 'Overdue ' || n || '-' || ?, 'ACTIVE', ?, CAST(? AS DATE)
                FROM generate_series(1, ?) AS n""", product, System.nanoTime(), adminId, day(-2), count);
    }

    private long goal(String title, String status, String startDate, String dueDate) {
        return jdbc.queryForObject("""
                INSERT INTO goals (created_on, updated_on, is_active, is_deleted, product_id, title, status,
                                   owner_user_id, start_date, due_date)
                VALUES (now(), now(), TRUE, FALSE, ?, ?, ?, ?, CAST(? AS DATE), CAST(? AS DATE))
                RETURNING id""", Long.class, product, title, status, adminId, startDate, dueDate);
    }

    private long task(long goalId, String status, String dueDate) {
        return jdbc.queryForObject("""
                INSERT INTO tasks (created_on, updated_on, is_active, is_deleted, product_id, goal_id, title, status,
                                   priority, reporter_user_id, due_date, position)
                VALUES (now(), now(), TRUE, FALSE, ?, ?, 'Task', ?, 'LOW', ?, CAST(? AS DATE), 0)
                RETURNING id""", Long.class, product, goalId, status, adminId, dueDate);
    }

    private static String day(int daysFromToday) {
        return LocalDate.now(ZoneOffset.UTC).plusDays(daysFromToday).toString();
    }

    private long createdId(ResultActions result) throws Exception {
        return json(result.andExpect(status().isCreated())).path("data").path("id").asLong();
    }

    private JsonNode json(ResultActions result) throws Exception {
        return jsonMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
