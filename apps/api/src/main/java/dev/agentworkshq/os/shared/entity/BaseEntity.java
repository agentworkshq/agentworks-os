package dev.agentworkshq.os.shared.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.proxy.HibernateProxy;

/**
 * Identifier, audit timestamps and state flags shared by all entities.
 *
 * <p>Rules for every use of this class:
 * <ul>
 *   <li>Each concrete entity must be annotated with {@code @SQLRestriction("IS_DELETED = false")}.
 *       Nothing here filters soft-deleted rows.</li>
 *   <li>Bulk {@code UPDATE} queries skip the lifecycle callbacks, so they must set {@code UPDATED_ON}
 *       themselves.</li>
 *   <li>A subclass that overrides {@link #onCreate()} or {@link #onUpdate()} must call {@code super}.</li>
 * </ul>
 */
@Getter
@Setter
@MappedSuperclass
public abstract class BaseEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID", nullable = false, updatable = false)
    @JsonProperty("id")
    private Long id;

    @Column(name = "CREATED_ON", nullable = false, updatable = false)
    private Instant createdOn;

    @Column(name = "UPDATED_ON", nullable = false)
    private Instant updatedOn;

    @JsonIgnore
    @Getter(onMethod_ = @JsonIgnore)
    @Column(name = "IS_ACTIVE", nullable = false)
    private boolean active;

    @JsonIgnore
    @Getter(onMethod_ = @JsonIgnore)
    @Column(name = "IS_DELETED", nullable = false)
    private boolean deleted;

    protected BaseEntity() {
    }

    /** Creates a reference to an existing row, for example to set a foreign key. */
    protected BaseEntity(Long id) {
        this.id = id;
    }

    @PrePersist
    protected void onCreate() {
        active = true;
        deleted = false;
        createdOn = now();
        updatedOn = createdOn;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedOn = now();
    }

    @JsonIgnore
    public boolean isNew() {
        return id == null;
    }

    /** Entities are equal when they are of the same entity type and have the same assigned id. */
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof BaseEntity entity) || entityType(this) != entityType(entity)) {
            return false;
        }
        // The getter is used because the fields of an uninitialised proxy are empty.
        return getId() != null && getId().equals(entity.getId());
    }

    /** Constant per entity type, so the hash does not change when the id is assigned on save. */
    @Override
    public int hashCode() {
        return entityType(this).hashCode();
    }

    private static Class<?> entityType(Object entity) {
        return entity instanceof HibernateProxy proxy
                ? proxy.getHibernateLazyInitializer().getPersistentClass()
                : entity.getClass();
    }

    // The database keeps microseconds, so the value in memory matches the stored one.
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
