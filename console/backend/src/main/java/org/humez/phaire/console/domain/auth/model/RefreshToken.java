package org.humez.phaire.console.domain.auth.model;

import java.time.Instant;
import java.util.UUID;

public class RefreshToken {

    private final UUID id;
    private final UserId userId;
    private final String tokenHash;   // SHA-256 du token opaque
    private final Instant expiresAt;
    private Instant revokedAt;

    public RefreshToken(UUID id, UserId userId, String tokenHash, Instant expiresAt) {
        this.id = id;
        this.userId = userId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    public boolean isValid() {
        return revokedAt == null && Instant.now().isBefore(expiresAt);
    }

    public void revoke() {
        this.revokedAt = Instant.now();
    }

    public UUID getId()           { return id; }
    public UserId getUserId()     { return userId; }
    public String getTokenHash()  { return tokenHash; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getRevokedAt() { return revokedAt; }
}
