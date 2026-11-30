package dev.agentworkshq.os.core.entity;

import dev.agentworkshq.os.core.service.InviteStatus;
import dev.agentworkshq.os.core.service.Role;
import dev.agentworkshq.os.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;

/** An invitation for an email address to join an organization. */
@Entity
@Table(name = "INVITES")
@SQLRestriction("IS_DELETED = false")
@Getter
@Setter
public class Invite extends BaseEntity {

    @Column(name = "ORG_ID", nullable = false, updatable = false)
    private Long orgId;

    /** Always stored in lower case. */
    @Column(name = "EMAIL", nullable = false, updatable = false, length = 254)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "ROLE", nullable = false, updatable = false, length = 20)
    private Role role;

    /** The team to join on acceptance, or {@code null}. The team is owned by another module. */
    @Column(name = "TEAM_ID", updatable = false)
    private Long teamId;

    /** SHA-256 of the token in the invite link. The token itself is never stored. */
    @Column(name = "TOKEN_HASH", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "STATUS", nullable = false, length = 20)
    private InviteStatus status;

    @Column(name = "INVITED_BY", nullable = false, updatable = false)
    private Long invitedBy;

    @Column(name = "EXPIRES_AT", nullable = false)
    private Instant expiresAt;

    @Column(name = "ACCEPTED_AT")
    private Instant acceptedAt;

    /** The stored status, except that a pending invite past its expiry time counts as expired. */
    public InviteStatus statusAt(Instant now) {
        return status == InviteStatus.PENDING && !expiresAt.isAfter(now) ? InviteStatus.EXPIRED : status;
    }
}
