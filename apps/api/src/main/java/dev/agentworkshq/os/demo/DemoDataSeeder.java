package dev.agentworkshq.os.demo;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds a demo organization with one admin, a product, two teams, a few members, two goals and some
 * tasks. It runs after the database migrations, only with the {@code demo} profile and never together
 * with {@code prod}. When the demo organization already exists it only adds the goals that are missing.
 */
@Component
@Profile("demo & !prod")
class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final String ORG_SLUG = "demo-org";
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_BYTES = 72;

    private record Person(String name, String email, String role) {
    }

    private static final List<Person> PEOPLE = List.of(
            new Person("Demo Admin", "admin@demo.example", "ADMIN"),
            new Person("Dana Lead", "dana@demo.example", "LEAD"),
            new Person("Sam Builder", "sam@demo.example", "MEMBER"),
            new Person("Riley Designer", "riley@demo.example", "MEMBER"));

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final String password;

    DemoDataSeeder(JdbcTemplate jdbc, PasswordEncoder passwordEncoder,
                   @Value("${app.demo.password:}") String password) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH
                || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new IllegalStateException("DEMO_PASSWORD must be set to " + MIN_PASSWORD_LENGTH
                    + " to " + MAX_PASSWORD_BYTES + " characters when the demo profile is active.");
        }
        List<Long> existing = jdbc.queryForList("SELECT ID FROM ORGANIZATIONS WHERE SLUG = ?", Long.class, ORG_SLUG);
        if (!existing.isEmpty()) {
            // An organization seeded before goals existed still gets its goals, once.
            seedGoals(existing.get(0));
            log.info("Demo organization is already present, nothing more to seed");
            return;
        }
        Timestamp now = Timestamp.from(Instant.now());
        String hash = passwordEncoder.encode(password);

        long[] userIds = new long[PEOPLE.size()];
        for (int i = 0; i < PEOPLE.size(); i++) {
            Person person = PEOPLE.get(i);
            userIds[i] = insert("INSERT INTO USERS (CREATED_ON, UPDATED_ON, IS_ACTIVE, IS_DELETED, NAME, EMAIL, "
                    + "PASSWORD_HASH, EMAIL_VERIFIED) VALUES (?, ?, TRUE, FALSE, ?, ?, ?, TRUE)",
                    now, now, person.name(), person.email(), hash);
        }
        long orgId = insert("INSERT INTO ORGANIZATIONS (CREATED_ON, UPDATED_ON, IS_ACTIVE, IS_DELETED, NAME, SLUG, "
                + "OWNER_ID) VALUES (?, ?, TRUE, FALSE, ?, ?, ?)", now, now, "Demo Organization", ORG_SLUG, userIds[0]);
        for (int i = 0; i < PEOPLE.size(); i++) {
            jdbc.update("INSERT INTO ORG_MEMBERS (CREATED_ON, UPDATED_ON, IS_ACTIVE, IS_DELETED, ORG_ID, USER_ID, "
                    + "ROLE) VALUES (?, ?, TRUE, FALSE, ?, ?, ?)", now, now, orgId, userIds[i], PEOPLE.get(i).role());
        }
        long productId = insert("INSERT INTO PRODUCTS (CREATED_ON, UPDATED_ON, IS_ACTIVE, IS_DELETED, ORG_ID, NAME, "
                + "DESCRIPTION) VALUES (?, ?, TRUE, FALSE, ?, ?, ?)", now, now, orgId, "Demo Product",
                "A sample product to explore the workspace.");
        long platformTeam = insertTeam(now, productId, "Platform", "Backend services and infrastructure.", userIds[1]);
        long designTeam = insertTeam(now, productId, "Design", "Product design and user research.", userIds[3]);
        addTeamMember(now, platformTeam, userIds[1], "LEAD");
        addTeamMember(now, platformTeam, userIds[2], "MEMBER");
        addTeamMember(now, designTeam, userIds[3], "LEAD");
        addTeamMember(now, designTeam, userIds[2], "MEMBER");
        seedGoals(orgId);
        log.info("Seeded the demo organization with {} people", PEOPLE.size());
    }

    /** A goal of the demo: when it starts and ends, counted in days from today, and who owns it. */
    private record DemoGoal(String title, String description, int ownerIndex, int startOffset, int dueOffset) {
    }

    /** A task of the demo. A goal index of -1 leaves it without a goal; a null due offset without a date. */
    private record DemoTask(String title, String status, String priority, int assigneeIndex, Integer dueOffset,
                            int goalIndex) {
    }

    private static final List<DemoGoal> GOALS = List.of(
            new DemoGoal("Launch the public beta", "Everything needed to open the product to the first users.",
                    1, -30, 21),
            new DemoGoal("Cut the signup drop-off", "Make the first run so smooth that people finish signing up.",
                    3, -14, 5));

    private static final List<DemoTask> TASKS = List.of(
            new DemoTask("Set up the production environment", "DONE", "HIGH", 1, -20, 0),
            new DemoTask("Write the onboarding guide", "DONE", "MEDIUM", 2, -10, 0),
            new DemoTask("Fix the slow dashboard query", "IN_PROGRESS", "HIGH", 2, 7, 0),
            new DemoTask("Prepare the launch announcement", "TODO", "LOW", 3, 18, 0),
            new DemoTask("Shorten the signup form", "DONE", "MEDIUM", 3, -5, 1),
            new DemoTask("Add a progress bar to onboarding", "IN_REVIEW", "MEDIUM", 3, 2, 1),
            new DemoTask("Send the welcome email after signup", "TODO", "HIGH", 2, -1, 1),
            new DemoTask("Review the colour palette", "TODO", "LOW", 3, null, -1),
            new DemoTask("Plan the next quarter", "TODO", "MEDIUM", 0, 30, -1),
            new DemoTask("Upgrade the database driver", "IN_PROGRESS", "LOW", 1, null, -1),
            new DemoTask("Collect feedback from early users", "TODO", "MEDIUM", 0, 14, -1),
            new DemoTask("Clean up old feature flags", "TODO", "LOW", 2, null, -1),
            new DemoTask("Update the pricing page copy", "IN_REVIEW", "LOW", 3, 3, -1),
            new DemoTask("Document the release process", "DONE", "LOW", 1, -3, -1));

    /**
     * Gives every product of the organization that has no goals yet two goals, one on track and one at
     * risk, and puts about half of its tasks on them. A product without tasks first gets demo tasks.
     * Products that already have goals, even deleted ones, are left alone, so this can run again.
     */
    private void seedGoals(long orgId) {
        Long ownerId = jdbc.queryForObject("SELECT OWNER_ID FROM ORGANIZATIONS WHERE ID = ?", Long.class, orgId);
        long admin = ownerId == null ? 0 : ownerId;
        List<Long> people = new ArrayList<>();
        for (Person person : PEOPLE) {
            List<Long> ids = jdbc.queryForList("SELECT ID FROM USERS WHERE EMAIL = ?", Long.class, person.email());
            people.add(ids.isEmpty() ? admin : ids.get(0));
        }
        Timestamp now = Timestamp.from(Instant.now());
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        for (Long productId : jdbc.queryForList(
                "SELECT ID FROM PRODUCTS WHERE ORG_ID = ? AND IS_DELETED = FALSE ORDER BY ID", Long.class, orgId)) {
            Integer goals = jdbc.queryForObject("SELECT COUNT(*) FROM GOALS WHERE PRODUCT_ID = ?", Integer.class,
                    productId);
            if (goals != null && goals > 0) {
                continue;
            }
            long[] goalIds = new long[GOALS.size()];
            for (int i = 0; i < GOALS.size(); i++) {
                DemoGoal goal = GOALS.get(i);
                goalIds[i] = insert("INSERT INTO GOALS (CREATED_ON, UPDATED_ON, IS_ACTIVE, IS_DELETED, PRODUCT_ID, "
                        + "TITLE, DESCRIPTION, STATUS, OWNER_USER_ID, START_DATE, DUE_DATE) "
                        + "VALUES (?, ?, TRUE, FALSE, ?, ?, ?, 'ACTIVE', ?, ?, ?)", now, now, productId, goal.title(),
                        goal.description(), people.get(goal.ownerIndex()),
                        Date.valueOf(today.plusDays(goal.startOffset())),
                        Date.valueOf(today.plusDays(goal.dueOffset())));
            }
            Integer tasks = jdbc.queryForObject("SELECT COUNT(*) FROM TASKS WHERE PRODUCT_ID = ? AND IS_DELETED = FALSE",
                    Integer.class, productId);
            if (tasks == null || tasks == 0) {
                insertDemoTasks(now, today, productId, admin, people, goalIds);
            } else {
                linkEveryOtherTask(productId, goalIds);
            }
        }
    }

    private void insertDemoTasks(Timestamp now, LocalDate today, long productId, long reporter, List<Long> people,
                                 long[] goalIds) {
        Map<String, Integer> nextPosition = new HashMap<>();
        for (DemoTask task : TASKS) {
            int position = nextPosition.merge(task.status(), 1, Integer::sum) - 1;
            jdbc.update("INSERT INTO TASKS (CREATED_ON, UPDATED_ON, IS_ACTIVE, IS_DELETED, PRODUCT_ID, GOAL_ID, TITLE, "
                    + "STATUS, PRIORITY, ASSIGNEE_USER_ID, REPORTER_USER_ID, DUE_DATE, POSITION) "
                    + "VALUES (?, ?, TRUE, FALSE, ?, ?, ?, ?, ?, ?, ?, ?, ?)", now, now, productId,
                    task.goalIndex() < 0 ? null : goalIds[task.goalIndex()], task.title(), task.status(),
                    task.priority(), people.get(task.assigneeIndex()), reporter,
                    task.dueOffset() == null ? null : Date.valueOf(today.plusDays(task.dueOffset())), position);
        }
    }

    /** For a product whose tasks exist already: every second one, in the order they were made. */
    private void linkEveryOtherTask(long productId, long[] goalIds) {
        List<Long> taskIds = jdbc.queryForList(
                "SELECT ID FROM TASKS WHERE PRODUCT_ID = ? AND IS_DELETED = FALSE ORDER BY ID", Long.class, productId);
        for (int i = 0; i < taskIds.size(); i += 2) {
            jdbc.update("UPDATE TASKS SET GOAL_ID = ? WHERE ID = ?", goalIds[(i / 2) % goalIds.length],
                    taskIds.get(i));
        }
    }

    private long insertTeam(Timestamp now, long productId, String name, String description, long leadUserId) {
        return insert("INSERT INTO TEAMS (CREATED_ON, UPDATED_ON, IS_ACTIVE, IS_DELETED, PRODUCT_ID, NAME, "
                + "DESCRIPTION, LEAD_USER_ID) VALUES (?, ?, TRUE, FALSE, ?, ?, ?, ?)",
                now, now, productId, name, description, leadUserId);
    }

    private void addTeamMember(Timestamp now, long teamId, long userId, String role) {
        jdbc.update("INSERT INTO TEAM_MEMBERS (CREATED_ON, UPDATED_ON, IS_ACTIVE, IS_DELETED, TEAM_ID, USER_ID, "
                + "ROLE) VALUES (?, ?, TRUE, FALSE, ?, ?, ?)", now, now, teamId, userId, role);
    }

    private long insert(String sql, Object... args) {
        Long id = jdbc.queryForObject(sql + " RETURNING ID", Long.class, args);
        return id == null ? 0 : id;
    }
}
