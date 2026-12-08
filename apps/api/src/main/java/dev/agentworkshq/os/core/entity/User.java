package dev.agentworkshq.os.core.entity;

import dev.agentworkshq.os.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "USERS")
@SQLRestriction("IS_DELETED = false")
@Getter
@Setter
public class User extends BaseEntity {

    @Column(name = "NAME", nullable = false, length = 100)
    private String name;

    /** Always stored in lower case. */
    @Column(name = "EMAIL", nullable = false, unique = true, length = 254)
    private String email;

    @Column(name = "PASSWORD_HASH", nullable = false, length = 100)
    private String passwordHash;

    /** Raised on every password change, which ends the sessions started before it. */
    @Column(name = "PASSWORD_VERSION", nullable = false)
    private int passwordVersion;

    // True until addresses are verified by mail.
    @Column(name = "EMAIL_VERIFIED", nullable = false)
    private boolean emailVerified = true;
}
