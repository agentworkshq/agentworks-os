package dev.agentworkshq.os;

import static org.assertj.core.api.Assertions.assertThat;

import dev.agentworkshq.entityfixture.Note;
import jakarta.persistence.EntityManager;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;

// Only the fixture entity is scanned here, so the application's repositories are switched off.
@DataJpaTest(properties = {"spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.data.jpa.repositories.enabled=false"})
@Import({TestcontainersConfiguration.class, BaseEntityPersistenceTest.FixtureEntities.class})
class BaseEntityPersistenceTest {

    @TestConfiguration(proxyBeanMethods = false)
    @EntityScan(basePackageClasses = Note.class)
    static class FixtureEntities {
    }

    @Autowired
    private EntityManager entityManager;

    @Test
    void savingSetsIdFlagsAndTimestamps() {
        Note note = persistedNote();

        Note stored = entityManager.find(Note.class, note.getId());

        assertThat(stored.isActive()).isTrue();
        assertThat(stored.isDeleted()).isFalse();
        assertThat(stored.getCreatedOn()).isEqualTo(note.getCreatedOn());
        assertThat(stored.getUpdatedOn()).isEqualTo(note.getUpdatedOn());
    }

    @Test
    void softDeletedRowsAreNotRead() {
        Note note = persistedNote();

        entityManager.find(Note.class, note.getId()).setDeleted(true);
        entityManager.flush();
        entityManager.clear();

        assertThat(entityManager.createQuery("select n from Note n", Note.class).getResultList()).isEmpty();
    }

    @Test
    void uninitialisedProxyEqualsTheEntity() {
        Note note = persistedNote();

        Note proxy = entityManager.getReference(Note.class, note.getId());

        assertThat(Hibernate.isInitialized(proxy)).isFalse();
        assertThat(note.equals(proxy)).isTrue();
        assertThat(proxy.equals(note)).isTrue();
        assertThat(proxy.hashCode()).isEqualTo(note.hashCode());
    }

    /** Saves a note and empties the persistence context, so that later reads go to the database. */
    private Note persistedNote() {
        Note note = new Note();
        note.setTitle("First");
        entityManager.persist(note);
        entityManager.flush();
        entityManager.clear();
        return note;
    }
}
