package dev.agentworkshq.os.shared.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Map;
import org.hibernate.proxy.HibernateProxy;
import org.hibernate.proxy.LazyInitializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@JsonTest
class BaseEntityTest {

    @Autowired
    private JsonMapper jsonMapper;

    // Not annotated with @Entity, so the application's entity scan ignores these classes.
    private static class Invoice extends BaseEntity {
        Invoice() {
        }

        Invoice(Long id) {
            super(id);
        }
    }

    private static class Receipt extends BaseEntity {
        Receipt(Long id) {
            super(id);
        }
    }

    private static class InvoiceProxy extends Invoice implements HibernateProxy {
        private final LazyInitializer initializer = mock(LazyInitializer.class);

        InvoiceProxy(Long id) {
            super(id);
            doReturn(Invoice.class).when(initializer).getPersistentClass();
            when(initializer.getIdentifier()).thenReturn(id);
        }

        @Override
        public Object writeReplace() {
            return this;
        }

        @Override
        public LazyInitializer getHibernateLazyInitializer() {
            return initializer;
        }
    }

    @Test
    void jsonHasIdAndIsoTimestampsButNoStateFlags() {
        Invoice invoice = new Invoice(7L);
        invoice.setCreatedOn(Instant.parse("2026-09-19T10:15:30Z"));
        invoice.setUpdatedOn(Instant.parse("2026-09-20T08:00:00.123456Z"));
        invoice.setActive(true);
        invoice.setDeleted(true);

        Map<String, Object> json = jsonMapper.readValue(
                jsonMapper.writeValueAsString(invoice), new TypeReference<>() {});

        assertThat(json).containsOnly(
                Map.entry("id", 7),
                Map.entry("createdOn", "2026-09-19T10:15:30Z"),
                Map.entry("updatedOn", "2026-09-20T08:00:00.123456Z"));
    }

    @Test
    void stateFlagsCannotBeSetFromJson() {
        Invoice invoice = jsonMapper.readerForUpdating(new Invoice())
                .readValue("{\"active\": true, \"deleted\": true}");

        assertThat(invoice.isActive()).isFalse();
        assertThat(invoice.isDeleted()).isFalse();
    }

    @Test
    void createSetsFlagsAndEqualTimestamps() {
        Invoice invoice = new Invoice();
        invoice.setDeleted(true);

        invoice.onCreate();

        assertThat(invoice.isActive()).isTrue();
        assertThat(invoice.isDeleted()).isFalse();
        assertThat(invoice.getCreatedOn()).isNotNull().isEqualTo(invoice.getUpdatedOn());
    }

    @Test
    void updateChangesOnlyTheUpdateTimestamp() {
        Instant past = Instant.parse("2020-01-01T00:00:00Z");
        Invoice invoice = new Invoice(1L);
        invoice.setCreatedOn(past);
        invoice.setUpdatedOn(past);

        invoice.onUpdate();

        assertThat(invoice.getCreatedOn()).isEqualTo(past);
        assertThat(invoice.getUpdatedOn()).isAfter(past);
    }

    @Test
    void equalityUsesTypeAndId() {
        assertThat(new Invoice(1L))
                .isEqualTo(new Invoice(1L))
                .isNotEqualTo(new Invoice(2L))
                .isNotEqualTo(new Receipt(1L))
                .isNotEqualTo(null);
    }

    @Test
    void unsavedEntitiesAreEqualOnlyToThemselves() {
        Invoice invoice = new Invoice();

        assertThat(invoice).isEqualTo(invoice).isNotEqualTo(new Invoice());
        assertThat(invoice.isNew()).isTrue();
        assertThat(new Invoice(1L).isNew()).isFalse();
    }

    @Test
    void hashCodeDoesNotChangeWhenTheIdIsAssigned() {
        Invoice invoice = new Invoice();
        int before = invoice.hashCode();

        invoice.setId(1L);

        assertThat(invoice.hashCode()).isEqualTo(before);
    }

    @Test
    void proxyEqualsTheEntityItStandsFor() {
        Invoice invoice = new Invoice(1L);
        Invoice proxy = new InvoiceProxy(1L);

        assertThat(invoice.equals(proxy)).isTrue();
        assertThat(proxy.equals(invoice)).isTrue();
        assertThat(proxy.hashCode()).isEqualTo(invoice.hashCode());
    }
}
