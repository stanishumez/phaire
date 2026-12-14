package org.humez.phaire.console.domain.tool.model;

import java.util.UUID;

public record ToolId(UUID value) {

    public static ToolId generate() {
        return new ToolId(UUID.randomUUID());
    }

    public static ToolId of(String id) {
        return new ToolId(UUID.fromString(id));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
