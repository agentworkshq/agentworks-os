package dev.agentworkshq.entityfixture;

import dev.agentworkshq.os.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;

/**
 * Test entity for the persistence behaviour of {@link BaseEntity}. It lives outside the application's
 * base package so that other tests, which validate the schema, do not pick it up.
 */
@Entity
@Table(name = "NOTE")
@SQLRestriction("IS_DELETED = false")
@Getter
@Setter
public class Note extends BaseEntity {

    @Column(name = "TITLE", nullable = false)
    private String title;
}
