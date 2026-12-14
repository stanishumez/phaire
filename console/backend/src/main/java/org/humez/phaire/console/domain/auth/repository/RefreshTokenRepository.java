package org.humez.phaire.console.domain.auth.repository;

import org.humez.phaire.console.domain.auth.model.RefreshToken;
import org.humez.phaire.console.domain.auth.model.UserId;

import java.util.Optional;

public interface RefreshTokenRepository {
    RefreshToken save(RefreshToken token);
    Optional<RefreshToken> findByTokenHash(String hash);
    void revokeAllForUser(UserId userId);
}
