package org.humez.phaire.console.infrastructure.persistence.auth;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "console_refresh_tokens")
class RefreshTokenJpaEntity {

    @Id
    UUID id;

    @Column(nullable = false)
    UUID userId;

    @Column(nullable = false, unique = true)
    String tokenHash;

    @Column(nullable = false)
    Instant expiresAt;

    Instant revokedAt;
}
