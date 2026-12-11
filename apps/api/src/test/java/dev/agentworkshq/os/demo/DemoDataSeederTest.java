package dev.agentworkshq.os.demo;

import static org.assertj.core.api.Assertions.assertThat;

import dev.agentworkshq.os.TestcontainersConfiguration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

// Started with the demo profile, so that the seed runs once when the application starts.
@SpringBootTest(properties = {"spring.profiles.active=demo", "app.demo.password=demo-password-123",
        "management.health.mail.enabled=false"})
@Import(TestcontainersConfiguration.class)
class DemoDataSeederTest {

    @Autowired
    private DemoDataSeeder seeder;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void everyDemoProductGetsTwoGoalsAtDifferentHealthWithAboutHalfOfItsTasksLinked() {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM products", Integer.class)).isEqualTo(1);
        List<Map<String, Object>> goals = jdbc.queryForList(
                "SELECT id, status, owner_user_id, start_date, due_date FROM goals ORDER BY id");
        assertThat(goals).hasSize(2);
        assertThat(goals).allSatisfy(goal -> {
            assertThat(goal).containsEntry("status", "ACTIVE");
            assertThat(goal.get("owner_user_id")).isNotNull();
            assertThat(goal.get("start_date")).isNotNull();
            assertThat(goal.get("due_date")).isNotNull();
        });
        int tasks = count("SELECT COUNT(*) FROM tasks");
        int linked = count("SELECT COUNT(*) FROM tasks WHERE goal_id IS NOT NULL");
        assertThat(tasks).isGreaterThan(0);
        assertThat(linked * 2).isBetween(tasks - 2, tasks + 2);
        // One goal is well ahead of its due date, the other is close to it with work left.
        assertThat(count("SELECT COUNT(*) FROM goals WHERE due_date > (now() AT TIME ZONE 'UTC')::date + 7")).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM goals WHERE due_date <= (now() AT TIME ZONE 'UTC')::date + 7")).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM tasks WHERE goal_id IS NOT NULL AND status = 'DONE'")).isPositive();
        assertThat(count("SELECT COUNT(*) FROM tasks WHERE goal_id IS NOT NULL AND status <> 'DONE'")).isPositive();
    }

    @Test
    void runningTheSeedAgainChangesNothing() {
        List<String> before = snapshot();

        seeder.run(null);
        seeder.run(null);

        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void anOrganizationSeededBeforeGoalsExistedGetsItsGoalsOnce() {
        jdbc.update("UPDATE tasks SET goal_id = NULL");
        jdbc.update("DELETE FROM goals");

        seeder.run(null);
        List<String> afterFirst = snapshot();
        seeder.run(null);

        assertThat(count("SELECT COUNT(*) FROM goals")).isEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM tasks WHERE goal_id IS NOT NULL")).isPositive();
        assertThat(snapshot()).isEqualTo(afterFirst);
    }

    private int count(String sql) {
        Integer value = jdbc.queryForObject(sql, Integer.class);
        return value == null ? 0 : value;
    }

    private List<String> snapshot() {
        List<String> rows = new java.util.ArrayList<>();
        for (String table : List.of("organizations", "users", "org_members", "products", "teams", "team_members",
                "goals", "tasks")) {
            rows.addAll(jdbc.queryForList("SELECT CAST(t AS TEXT) FROM " + table + " t ORDER BY id", String.class));
        }
        return rows;
    }
}
