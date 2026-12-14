package org.humez.phaire.console.domain.tool;

import org.humez.phaire.console.domain.shared.DomainException;

import org.humez.phaire.console.domain.agent.model.RiskLevel;
import org.humez.phaire.console.domain.tool.model.Tool;
import org.humez.phaire.console.domain.tool.model.ToolCategory;
import org.humez.phaire.console.domain.tool.model.ToolId;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ToolRoutingTest {

    private static Tool tool(boolean requiresSecret) {
        return new Tool(ToolId.generate(), "data__query", "mock", null, ToolCategory.READ, RiskLevel.LOW,
                requiresSecret, false, null, null, Instant.now());
    }

    @Test
    void secretTool_withoutVaultLocation_isRejected() {
        assertThatThrownBy(() -> tool(true).configureRouting(
                new Tool.GatewayRouting("http://up/mcp", "secret/data/db", null, "_auth_token")))
                .isInstanceOf(DomainException.class)
                .hasFieldOrPropertyWithValue("code", "tool.secret-location-required");
    }

    @Test
    void secretTool_withVaultLocation_isAccepted() {
        Tool t = tool(true);
        t.configureRouting(new Tool.GatewayRouting("http://up/mcp", "secret/data/db", "token", "_auth_token"));
        assertThat(t.getRouting().hasSecretInjection()).isTrue();
    }

    @Test
    void nullRouting_onToolWithoutSecret_meansNotRoutable() {
        Tool t = tool(false);
        t.configureRouting(null);
        assertThat(t.getRouting().isRoutable()).isFalse();
    }
}
