package org.humez.phaire.console.domain.auth.service;

import org.springframework.stereotype.Component;

import java.time.Duration;

/** Règles métier sur la durée de vie des tokens — ici et nulle part ailleurs. */
@Component
public class TokenPolicy {

    public Duration accessTokenTtl()  { return Duration.ofHours(1); }
    public Duration refreshTokenTtl() { return Duration.ofDays(7); }
}
