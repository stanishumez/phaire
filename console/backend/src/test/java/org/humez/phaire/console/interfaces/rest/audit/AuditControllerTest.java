package org.humez.phaire.console.interfaces.rest.audit;

import org.humez.phaire.console.application.audit.ExportAuditUseCase;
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

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.config.Customizer.withDefaults;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuditController.class)
@Import(AuditControllerTest.TestSecurityConfig.class)
class AuditControllerTest {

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
    @MockitoBean ExportAuditUseCase exportUseCase;

    // ── HITL export ───────────────────────────────────────────────────────────

    @Test
    void exportHitl_withoutJwt_returns401() throws Exception {
        mvc.perform(get("/api/audit/export/hitl").param("from", "2026-01-01").param("to", "2026-01-31"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void exportHitl_withJwt_returns200WithCsvContentType() throws Exception {
        when(exportUseCase.exportHitlCsv(any(), any())).thenReturn("﻿id,requestedAt\n");

        mvc.perform(get("/api/audit/export/hitl")
                        .param("from", "2026-01-01")
                        .param("to", "2026-01-31")
                        .with(jwt()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"audit-hitl-2026-01-01-2026-01-31.csv\""));
    }

    // ── Agents export ─────────────────────────────────────────────────────────

    @Test
    void exportAgents_withoutJwt_returns401() throws Exception {
        mvc.perform(get("/api/audit/export/agents").param("from", "2026-01-01").param("to", "2026-01-31"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void exportAgents_withJwt_returns200WithCsvContentType() throws Exception {
        when(exportUseCase.exportAgentsCsv(any(), any())).thenReturn("﻿id,technicalId\n");

        mvc.perform(get("/api/audit/export/agents")
                        .param("from", "2026-01-01")
                        .param("to", "2026-01-31")
                        .with(jwt()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"audit-agents-2026-01-01-2026-01-31.csv\""));
    }
}
