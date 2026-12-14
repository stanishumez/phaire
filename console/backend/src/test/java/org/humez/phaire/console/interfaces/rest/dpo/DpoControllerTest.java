package org.humez.phaire.console.interfaces.rest.dpo;

import org.humez.phaire.console.application.dpo.DpoAgentUseCase;
import org.humez.phaire.console.application.dpo.DpoUserUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.config.Customizer.withDefaults;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(DpoController.class)
@Import(DpoControllerTest.TestSecurityConfig.class)
class DpoControllerTest {

    @TestConfiguration
    @EnableWebSecurity
    static class TestSecurityConfig {
        @Bean
        SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
            http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(withDefaults()));
            return http.build();
        }

        @Bean
        JwtDecoder jwtDecoder() {
            return token -> { throw new UnsupportedOperationException("use jwt() post-processor"); };
        }
    }

    @Autowired MockMvc mvc;
    @MockitoBean DpoAgentUseCase dpoAgent;
    @MockitoBean DpoUserUseCase dpoUser;

    private static final String AGENT_UUID = "00000000-0000-0000-0000-000000000001";
    private static final String USER_UUID  = "00000000-0000-0000-0000-000000000002";

    // ── Agents — auth ─────────────────────────────────────────────────────────

    @Test
    void listAgents_withoutJwt_returns401() throws Exception {
        mvc.perform(get("/api/dpo/agents")).andExpect(status().isUnauthorized());
    }

    @Test
    void listAgents_withJwt_returns200() throws Exception {
        when(dpoAgent.listPrivacyConfig()).thenReturn(List.of(
                new DpoAgentUseCase.AgentPrivacyEntry(
                        AGENT_UUID, "Agent Alpha", "tech-id", "FULL", 90,
                        "biz@corp.fr", "tech@corp.fr", 3L)));

        mvc.perform(get("/api/dpo/agents").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Agent Alpha"))
                .andExpect(jsonPath("$[0].logMode").value("FULL"))
                .andExpect(jsonPath("$[0].hitlCount").value(3));
    }

    @Test
    void exportAgent_withoutJwt_returns401() throws Exception {
        mvc.perform(get("/api/dpo/agents/{id}/export", AGENT_UUID))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void exportAgent_withJwt_returnsCsv() throws Exception {
        when(dpoAgent.exportHitlCsv(AGENT_UUID)).thenReturn("﻿id,requestedAt\n");

        mvc.perform(get("/api/dpo/agents/{id}/export", AGENT_UUID).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"dpo-agent-" + AGENT_UUID + ".csv\""));
    }

    @Test
    void purgeAgent_withoutJwt_returns401() throws Exception {
        mvc.perform(delete("/api/dpo/agents/{id}/purge", AGENT_UUID))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void purgeAgent_withJwt_returnsDeletedCount() throws Exception {
        when(dpoAgent.purgeHitlData(AGENT_UUID)).thenReturn(4);

        mvc.perform(delete("/api/dpo/agents/{id}/purge", AGENT_UUID).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deletedHitlRequests").value(4));
    }

    // ── Users — auth ──────────────────────────────────────────────────────────

    @Test
    void listUsers_withoutJwt_returns401() throws Exception {
        mvc.perform(get("/api/dpo/users")).andExpect(status().isUnauthorized());
    }

    @Test
    void listUsers_withJwt_returns200() throws Exception {
        when(dpoUser.listUsers()).thenReturn(List.of(
                new DpoUserUseCase.UserPrivacyEntry(USER_UUID, "admin", "Admin", Instant.now(), 1)));

        mvc.perform(get("/api/dpo/users").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].username").value("admin"))
                .andExpect(jsonPath("$[0].passkeyCount").value(1));
    }

    @Test
    void exportUser_withoutJwt_returns401() throws Exception {
        mvc.perform(get("/api/dpo/users/{id}/export", USER_UUID))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void exportUser_withJwt_returns200WithProfile() throws Exception {
        when(dpoUser.exportUserData(USER_UUID)).thenReturn(
                new DpoUserUseCase.UserExport(
                        USER_UUID, "admin", "Admin", Instant.now(),
                        List.of(), Instant.now()));

        mvc.perform(get("/api/dpo/users/{id}/export", USER_UUID).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.passkeys").isArray());
    }

    @Test
    void purgeUser_withoutJwt_returns401() throws Exception {
        mvc.perform(delete("/api/dpo/users/{id}/purge", USER_UUID))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void purgeUser_withJwt_returnsPurgeResult() throws Exception {
        when(dpoUser.purgeUserData(USER_UUID)).thenReturn(
                new DpoUserUseCase.PurgeResult(1, true, true));

        mvc.perform(delete("/api/dpo/users/{id}/purge", USER_UUID).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deletedPasskeys").value(1))
                .andExpect(jsonPath("$.revokedSessions").value(true))
                .andExpect(jsonPath("$.anonymized").value(true));
    }
}
