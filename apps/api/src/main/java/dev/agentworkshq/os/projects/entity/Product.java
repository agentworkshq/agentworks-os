package dev.agentworkshq.os.projects.entity;

import dev.agentworkshq.os.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "PRODUCTS")
@SQLRestriction("IS_DELETED = false")
@Getter
@Setter
public class Product extends BaseEntity {

    /** The organization that owns the product and, through it, its teams. */
    @Column(name = "ORG_ID", nullable = false, updatable = false)
    private Long orgId;

    @Column(name = "NAME", nullable = false, length = 100)
    private String name;

    @Column(name = "DESCRIPTION", length = 2000)
    private String description;
}
