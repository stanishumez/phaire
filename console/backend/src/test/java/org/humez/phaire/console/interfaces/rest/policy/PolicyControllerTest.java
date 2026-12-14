package org.humez.phaire.console.interfaces.rest.policy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.config.Customizer.withDefaults;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PolicyController.class)
@Import(PolicyControllerTest.TestSecurityConfig.class)
@TestPropertySource(properties = "phaire.opa.url=http://opa-test:8181")
class PolicyControllerTest {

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
    @MockitoBean PolicyJpaRepository repo;

    // ── Helpers ───────────────────────────────────────────────────────────────

    private PolicyEntity entity(String id, String label, String content) {
        PolicyEntity e = new PolicyEntity();
        e.id = id;
        e.label = label;
        e.content = content;
        e.updatedAt = Instant.parse("2026-01-01T00:00:00Z");
        e.updatedBy = "admin";
        return e;
    }

    // ── GET /api/policies ─────────────────────────────────────────────────────

    @Test
    void list_withoutJwt_returns401() throws Exception {
        mvc.perform(get("/api/policies"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void list_withJwt_returnsSummaries() throws Exception {
        when(repo.findAll()).thenReturn(List.of(
                entity("llm-allowlist", "LLM Allowlist", "package phaire.llm"),
                entity("mcp-allowlist", "MCP Allowlist", "package phaire.mcp")));

        mvc.perform(get("/api/policies").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value("llm-allowlist"))
                .andExpect(jsonPath("$[0].label").value("LLM Allowlist"))
                .andExpect(jsonPath("$[0].content").doesNotExist());
    }

    // ── GET /api/policies/{id} ────────────────────────────────────────────────

    @Test
    void get_withoutJwt_returns401() throws Exception {
        mvc.perform(get("/api/policies/llm-allowlist"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void get_withJwt_knownId_returnsDetailWithContent() throws Exception {
        when(repo.findById("llm-allowlist"))
                .thenReturn(Optional.of(entity("llm-allowlist", "LLM Allowlist", "package phaire.llm\ndefault allow = false")));

        mvc.perform(get("/api/policies/llm-allowlist").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("llm-allowlist"))
                .andExpect(jsonPath("$.content").value("package phaire.llm\ndefault allow = false"));
    }

    @Test
    void get_withJwt_unknownId_returns404() throws Exception {
        when(repo.findById("unknown")).thenReturn(Optional.empty());

        mvc.perform(get("/api/policies/unknown").with(jwt()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType("application/problem+json"))
                .andExpect(jsonPath("$.code").value("policy.not-found"))
                .andExpect(jsonPath("$.params.id").value("unknown"));
    }

    // ── PUT /api/policies/{id} ────────────────────────────────────────────────

    @Test
    void save_withoutJwt_returns401() throws Exception {
        mvc.perform(put("/api/policies/llm-allowlist")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"package phaire.llm"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void save_withJwt_unknownId_returns404() throws Exception {
        when(repo.findById("unknown")).thenReturn(Optional.empty());

        mvc.perform(put("/api/policies/unknown")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"package phaire.llm"}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void save_withJwt_updatesContentAndReturnsDetail() throws Exception {
        PolicyEntity existing = entity("llm-allowlist", "LLM Allowlist", "old content");
        when(repo.findById("llm-allowlist")).thenReturn(Optional.of(existing));
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(put("/api/policies/llm-allowlist")
                        .with(jwt().jwt(j -> j.claim("username", "operator")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"package phaire.llm\\ndefault allow = false"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("llm-allowlist"))
                .andExpect(jsonPath("$.content").value("package phaire.llm\ndefault allow = false"))
                .andExpect(jsonPath("$.updatedBy").value("operator"));
    }
}
