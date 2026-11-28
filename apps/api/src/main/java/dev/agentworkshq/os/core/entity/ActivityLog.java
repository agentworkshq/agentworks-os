package dev.agentworkshq.os.core.entity;

import dev.agentworkshq.os.core.service.ActivityAction;
import dev.agentworkshq.os.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "ACTIVITY_LOG")
@SQLRestriction("IS_DELETED = false")
@Getter
@Setter
public class ActivityLog extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "USER_ID", nullable = false)
    private User user;

    @Column(name = "ORG_ID")
    private Long orgId;

    @Enumerated(EnumType.STRING)
    @Column(name = "ACTION", nullable = false, length = 40)
    private ActivityAction action;

    /** Short free text. Never passwords, tokens or request bodies. */
    @Column(name = "DETAIL", length = 255)
    private String detail;
}
