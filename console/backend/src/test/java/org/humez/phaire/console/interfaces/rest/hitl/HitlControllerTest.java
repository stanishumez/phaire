package org.humez.phaire.console.interfaces.rest.hitl;

import org.humez.phaire.console.application.hitl.ApproveHitlRequestUseCase;
import org.humez.phaire.console.application.hitl.FindHitlRequestByIdUseCase;
import org.humez.phaire.console.application.hitl.ListPendingRequestsUseCase;
import org.humez.phaire.console.application.hitl.RejectHitlRequestUseCase;
import org.humez.phaire.console.application.hitl.SubmitHitlRequestUseCase;
import org.humez.phaire.console.domain.hitl.model.HitlRequest;
import org.humez.phaire.console.domain.hitl.model.HitlRequestId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.config.Customizer.withDefaults;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(HitlController.class)
@Import(HitlControllerTest.TestSecurityConfig.class)
class HitlControllerTest {

    /**
     * Minimal security that mirrors the HITL rules from SecurityConfig without
     * requiring WebAuthn JDBC repos or UserDetailsService.
     */
    @TestConfiguration
    @EnableWebSecurity
    static class TestSecurityConfig {

        @Bean
        SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
            http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/hitl/requests").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/hitl/requests/*").permitAll()
                        .anyRequest().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(withDefaults()));
            return http.build();
        }

        @Bean
        JwtDecoder jwtDecoder() {
            // jwt() post-processor injects the principal directly — decoder never called
            return token -> { throw new UnsupportedOperationException("use jwt() post-processor"); };
        }
    }

    private static final String KNOWN_ID = "00000000-0000-0000-0000-000000000001";

    @Autowired MockMvc mvc;

    @MockitoBean SubmitHitlRequestUseCase submitUseCase;
    @MockitoBean FindHitlRequestByIdUseCase findByIdUseCase;
    @MockitoBean ListPendingRequestsUseCase listUseCase;
    @MockitoBean ApproveHitlRequestUseCase approveUseCase;
    @MockitoBean RejectHitlRequestUseCase rejectUseCase;

    // ── Helpers ───────────────────────────────────────────────────────────────

    private HitlRequest samplePending() {
        return new HitlRequest(
                HitlRequestId.of(KNOWN_ID),
                "agents", "demo-agent", "admin__purge", "{}",
                Instant.now(), Instant.now().plusSeconds(600),
                null, null, null);
    }

    private HitlRequest sampleApproved() {
        HitlRequest r = samplePending();
        r.approve("operator");
        return r;
    }

    private HitlRequest sampleRejected() {
        HitlRequest r = samplePending();
        r.reject("operator", "too risky");
        return r;
    }

    // ── POST /api/hitl/requests — permitAll ───────────────────────────────────

    @Test
    void submit_withoutAuth_returns200() throws Exception {
        when(submitUseCase.execute(any())).thenReturn(samplePending());

        mvc.perform(post("/api/hitl/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"agentNamespace":"agents","agentServiceAccount":"demo-agent",
                                 "toolName":"admin__purge","argumentsJson":"{}"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(KNOWN_ID))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    // ── GET /api/hitl/requests/{id} — permitAll ───────────────────────────────

    @Test
    void getStatus_withoutAuth_knownId_returns200() throws Exception {
        when(findByIdUseCase.execute(KNOWN_ID)).thenReturn(Optional.of(samplePending()));

        mvc.perform(get("/api/hitl/requests/{id}", KNOWN_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(KNOWN_ID))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void getStatus_withoutAuth_unknownId_returns404() throws Exception {
        when(findByIdUseCase.execute(anyString())).thenReturn(Optional.empty());

        mvc.perform(get("/api/hitl/requests/{id}", KNOWN_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("hitl.not-found"));
    }

    // ── GET /api/hitl/requests — JWT required ─────────────────────────────────

    @Test
    void listPending_withoutJwt_returns401() throws Exception {
        mvc.perform(get("/api/hitl/requests"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listPending_withJwt_returns200() throws Exception {
        when(listUseCase.execute()).thenReturn(List.of(samplePending()));

        mvc.perform(get("/api/hitl/requests").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("PENDING"));
    }

    // ── PATCH /api/hitl/requests/{id}/approve — JWT required ──────────────────

    @Test
    void approve_withoutJwt_returns401() throws Exception {
        mvc.perform(patch("/api/hitl/requests/{id}/approve", KNOWN_ID))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void approve_withJwt_returns200WithDecidedBy() throws Exception {
        when(approveUseCase.execute(KNOWN_ID, "operator")).thenReturn(sampleApproved());

        mvc.perform(patch("/api/hitl/requests/{id}/approve", KNOWN_ID)
                        .with(jwt().jwt(j -> j.claim("username", "operator"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.decidedBy").value("operator"));
    }

    // ── PATCH /api/hitl/requests/{id}/reject — JWT required ───────────────────

    @Test
    void reject_withoutJwt_returns401() throws Exception {
        mvc.perform(patch("/api/hitl/requests/{id}/reject", KNOWN_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"too risky"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void reject_withJwt_returns200WithRejectReason() throws Exception {
        when(rejectUseCase.execute(KNOWN_ID, "operator", "too risky")).thenReturn(sampleRejected());

        mvc.perform(patch("/api/hitl/requests/{id}/reject", KNOWN_ID)
                        .with(jwt().jwt(j -> j.claim("username", "operator")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"too risky"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectReason").value("too risky"));
    }
}
