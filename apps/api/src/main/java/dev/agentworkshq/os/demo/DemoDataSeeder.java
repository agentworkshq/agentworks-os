package dev.agentworkshq.os.demo;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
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
 * Seeds a demo organization with one admin, a product, two teams and a few members. It runs after the
 * database migrations, only with the {@code demo} profile and never together with {@code prod}, and
 * does nothing when the demo organization already exists.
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
        Integer existing = jdbc.queryForObject("SELECT COUNT(*) FROM ORGANIZATIONS WHERE SLUG = ?",
                Integer.class, ORG_SLUG);
        if (existing != null && existing > 0) {
            log.info("Demo data is already present, nothing to seed");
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
        log.info("Seeded the demo organization with {} people", PEOPLE.size());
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
