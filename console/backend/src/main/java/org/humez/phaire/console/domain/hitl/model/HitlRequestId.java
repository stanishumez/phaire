package org.humez.phaire.console.domain.hitl.model;

import java.util.UUID;

public record HitlRequestId(UUID value) {

    public static HitlRequestId generate() {
        return new HitlRequestId(UUID.randomUUID());
    }

    public static HitlRequestId of(String value) {
        return new HitlRequestId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
