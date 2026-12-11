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

@Entity
@Table(name = "TASKS")
@SQLRestriction("IS_DELETED = false")
@Getter
@Setter
public class Task extends BaseEntity {

    /** The product, and through it the organization, the task belongs to. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "PRODUCT_ID", nullable = false, updatable = false)
    private Product product;

    /** A team of the same product, or {@code null}. */
    @Column(name = "TEAM_ID")
    private Long teamId;

    /** A goal of the same product, or {@code null}. */
    @Column(name = "GOAL_ID")
    private Long goalId;

    @Column(name = "TITLE", nullable = false, length = 200)
    private String title;

    @Column(name = "DESCRIPTION", length = 10000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "STATUS", nullable = false, length = 20)
    private TaskStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "PRIORITY", nullable = false, length = 20)
    private TaskPriority priority;

    /** The person working on the task, or {@code null}. May have been deactivated since. */
    @Column(name = "ASSIGNEE_USER_ID")
    private Long assigneeUserId;

    @Column(name = "REPORTER_USER_ID", nullable = false, updatable = false)
    private Long reporterUserId;

    @Column(name = "DUE_DATE")
    private LocalDate dueDate;

    /** Place inside the column of its status, counted from 0. */
    @Column(name = "POSITION", nullable = false)
    private int position;
}
