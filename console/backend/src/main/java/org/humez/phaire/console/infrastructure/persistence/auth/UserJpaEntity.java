package org.humez.phaire.console.infrastructure.persistence.auth;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "console_users")
class UserJpaEntity {

    @Id
    @Column(nullable = false)
    UUID id;

    @Column(nullable = false, unique = true)
    String username;

    @Column(nullable = false)
    String displayName;

    @Column(nullable = false)
    Instant createdAt;
}
