package dev.agentworkshq.os.projects.entity;

import dev.agentworkshq.os.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;

/** A target of one product that groups tasks. How far along it is follows from its tasks and is never stored. */
@Entity
@Table(name = "GOALS")
@SQLRestriction("IS_DELETED = false")
@Getter
@Setter
public class Goal extends BaseEntity {

    /** The product, and through it the organization, the goal belongs to. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "PRODUCT_ID", nullable = false, updatable = false)
    private Product product;

    @Column(name = "TITLE", nullable = false, length = 200)
    private String title;

    @Column(name = "DESCRIPTION", length = 5000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "STATUS", nullable = false, length = 20)
    private GoalStatus status;

    /** The person in charge, or {@code null}. May have been deactivated since. */
    @Column(name = "OWNER_USER_ID")
    private Long ownerUserId;

    @Column(name = "START_DATE")
    private LocalDate startDate;

    @Column(name = "DUE_DATE")
    private LocalDate dueDate;
}
