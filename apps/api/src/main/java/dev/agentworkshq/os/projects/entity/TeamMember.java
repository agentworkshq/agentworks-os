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
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "TEAM_MEMBERS", uniqueConstraints = @UniqueConstraint(columnNames = {"TEAM_ID", "USER_ID"}))
@SQLRestriction("IS_DELETED = false")
@Getter
@Setter
public class TeamMember extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "TEAM_ID", nullable = false, updatable = false)
    private Team team;

    @Column(name = "USER_ID", nullable = false, updatable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "ROLE", nullable = false, length = 20)
    private TeamRole role = TeamRole.MEMBER;
}
