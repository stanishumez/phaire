package org.humez.phaire.console.infrastructure.persistence.auth;

import org.humez.phaire.console.domain.auth.model.RefreshToken;
import org.humez.phaire.console.domain.auth.model.UserId;
import org.humez.phaire.console.domain.auth.repository.RefreshTokenRepository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

interface SpringDataRefreshTokenRepository extends JpaRepository<RefreshTokenJpaEntity, UUID> {
    Optional<RefreshTokenJpaEntity> findByTokenHash(String tokenHash);

    @Modifying
    @Query("UPDATE RefreshTokenJpaEntity t SET t.revokedAt = :now WHERE t.userId = :userId AND t.revokedAt IS NULL")
    void revokeAllByUserId(UUID userId, Instant now);
}

@Repository
class JpaRefreshTokenRepositoryImpl implements RefreshTokenRepository {

    private final SpringDataRefreshTokenRepository spring;

    JpaRefreshTokenRepositoryImpl(SpringDataRefreshTokenRepository spring) {
        this.spring = spring;
    }

    @Override
    public RefreshToken save(RefreshToken token) {
        spring.save(toEntity(token));
        return token;
    }

    @Override
    public Optional<RefreshToken> findByTokenHash(String hash) {
        return spring.findByTokenHash(hash).map(this::toDomain);
    }

    @Override
    @Transactional
    public void revokeAllForUser(UserId userId) {
        spring.revokeAllByUserId(userId.value(), Instant.now());
    }

    private RefreshTokenJpaEntity toEntity(RefreshToken t) {
        RefreshTokenJpaEntity e = new RefreshTokenJpaEntity();
        e.id = t.getId();
        e.userId = t.getUserId().value();
        e.tokenHash = t.getTokenHash();
        e.expiresAt = t.getExpiresAt();
        e.revokedAt = t.getRevokedAt();
        return e;
    }

    private RefreshToken toDomain(RefreshTokenJpaEntity e) {
        RefreshToken t = new RefreshToken(e.id, new UserId(e.userId), e.tokenHash, e.expiresAt);
        if (e.revokedAt != null) {
            t.revoke();
        }
        return t;
    }
}
