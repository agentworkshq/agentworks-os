package dev.agentworkshq.os.projects.entity;

import dev.agentworkshq.os.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "TASK_COMMENTS")
@SQLRestriction("IS_DELETED = false")
@Getter
@Setter
public class TaskComment extends BaseEntity {

    /** The task, and through it the product and the organization, the comment belongs to. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "TASK_ID", nullable = false, updatable = false)
    private Task task;

    /** The person who wrote it. They may have been deactivated or removed since. */
    @Column(name = "AUTHOR_USER_ID", nullable = false, updatable = false)
    private Long authorUserId;

    @Column(name = "BODY", nullable = false, length = 4000)
    private String body;
}
