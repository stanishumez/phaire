package org.humez.phaire.console.domain.hitl.service;

import org.springframework.stereotype.Component;

import java.time.Duration;

/** Règle métier : délai avant expiration automatique d'une demande HITL sans décision. */
@Component
public class HitlExpirationPolicy {

    public Duration defaultTimeout() {
        return Duration.ofMinutes(10);
    }
}
