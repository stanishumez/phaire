package org.humez.phaire.console.domain.auth.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class RefreshTokenTest {

    private RefreshToken token(Instant expiresAt) {
        return new RefreshToken(UUID.randomUUID(), UserId.generate(), "somehash", expiresAt);
    }

    @Test
    void isValid_whenActiveAndNotExpired() {
        assertThat(token(Instant.now().plusSeconds(3600)).isValid()).isTrue();
    }

    @Test
    void isValid_afterRevoke_returnsFalse() {
        RefreshToken rt = token(Instant.now().plusSeconds(3600));
        rt.revoke();
        assertThat(rt.isValid()).isFalse();
    }

    @Test
    void isValid_whenExpired_returnsFalse() {
        assertThat(token(Instant.now().minusSeconds(1)).isValid()).isFalse();
    }

    @Test
    void revoke_setsRevokedAt() {
        RefreshToken rt = token(Instant.now().plusSeconds(3600));
        assertThat(rt.getRevokedAt()).isNull();
        rt.revoke();
        assertThat(rt.getRevokedAt())
                .isNotNull()
                .isBefore(Instant.now().plusSeconds(1));
    }
}
