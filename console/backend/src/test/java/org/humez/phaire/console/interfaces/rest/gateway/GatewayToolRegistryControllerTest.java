package org.humez.phaire.console.interfaces.rest.gateway;

import org.humez.phaire.console.application.tool.ListToolsUseCase;
import org.humez.phaire.console.domain.agent.model.RiskLevel;
import org.humez.phaire.console.domain.tool.model.Tool;
import org.humez.phaire.console.domain.tool.model.ToolCategory;
import org.humez.phaire.console.domain.tool.model.ToolId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(GatewayToolRegistryController.class)
@Import(GatewayToolRegistryControllerTest.TestSecurityConfig.class)
class GatewayToolRegistryControllerTest {

    @TestConfiguration
    @EnableWebSecurity
    static class TestSecurityConfig {
        @Bean
        SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
            http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a.anyRequest().permitAll());
            return http.build();
        }
    }

    @Autowired MockMvc mvc;
    @MockitoBean ListToolsUseCase list;

    private static Tool tool(String name, boolean requiresSecret, boolean hitl, Tool.GatewayRouting routing) {
        Tool t = new Tool(ToolId.generate(), name, "mock", "desc", ToolCategory.READ, RiskLevel.LOW,
                requiresSecret, hitl, "{\"type\":\"object\"}", null, Instant.now());
        t.restoreRouting(routing);
        return t;
    }

    private static final String UPSTREAM = "http://mock-mcp-server:3200/mcp";

    @Test
    void publishesOnlyEnabledRoutableTools_withSecretLocation() throws Exception {
        Tool echo = tool("text__echo", false, false, new Tool.GatewayRouting(UPSTREAM, null, null, null));
        Tool query = tool("data__query", true, true,
                new Tool.GatewayRouting(UPSTREAM, "secret/data/mock-db", "token", "_auth_token"));
        Tool disabled = tool("admin__purge", false, true, new Tool.GatewayRouting(UPSTREAM, null, null, null));
        disabled.disable();
        Tool unrouted = tool("no__upstream", false, false, Tool.GatewayRouting.NONE);
        Tool secretMissing = tool("legacy__secret", true, false, new Tool.GatewayRouting(UPSTREAM, null, null, null));
        when(list.execute()).thenReturn(List.of(echo, query, disabled, unrouted, secretMissing));

        mvc.perform(get("/api/gateway/tool-registry"))
                .andExpect(status().isOk())
                .andExpect(header().exists("ETag"))
                .andExpect(jsonPath("$.tools.length()").value(2))
                .andExpect(jsonPath("$.tools[0].name").value("data__query"))
                .andExpect(jsonPath("$.tools[0].hitlByDefault").value(true))
                .andExpect(jsonPath("$.tools[0].secretInjection.vaultPath").value("secret/data/mock-db"))
                .andExpect(jsonPath("$.tools[0].secretInjection.vaultKey").value("token"))
                .andExpect(jsonPath("$.tools[0].secretInjection.paramName").value("_auth_token"))
                .andExpect(jsonPath("$.tools[1].name").value("text__echo"))
                .andExpect(jsonPath("$.tools[1].upstreamUrl").value(UPSTREAM))
                .andExpect(jsonPath("$.tools[1].secretInjection").doesNotExist());
    }

    @Test
    void returns304_whenRegistryUnchanged() throws Exception {
        when(list.execute()).thenReturn(List.of(
                tool("text__echo", false, false, new Tool.GatewayRouting(UPSTREAM, null, null, null))));

        String etag = mvc.perform(get("/api/gateway/tool-registry"))
                .andReturn().getResponse().getHeader("ETag");

        mvc.perform(get("/api/gateway/tool-registry").header("If-None-Match", etag))
                .andExpect(status().isNotModified());
    }

    @Test
    void etagChanges_whenToolDisabled() throws Exception {
        Tool echo = tool("text__echo", false, false, new Tool.GatewayRouting(UPSTREAM, null, null, null));
        when(list.execute()).thenReturn(List.of(echo));
        String before = mvc.perform(get("/api/gateway/tool-registry")).andReturn().getResponse().getHeader("ETag");

        echo.disable();

        mvc.perform(get("/api/gateway/tool-registry").header("If-None-Match", before))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tools.length()").value(0));
    }
}
