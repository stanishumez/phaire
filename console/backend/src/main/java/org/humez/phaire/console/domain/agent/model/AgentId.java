package org.humez.phaire.console.domain.agent.model;

import java.util.UUID;

public record AgentId(UUID value) {

    public static AgentId generate() {
        return new AgentId(UUID.randomUUID());
    }

    public static AgentId of(String id) {
        return new AgentId(UUID.fromString(id));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
