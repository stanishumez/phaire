package org.humez.phaire.console.interfaces.rest.agents;

import org.humez.phaire.console.application.agent.*;
import org.humez.phaire.console.domain.agent.repository.AgentRepository;
import org.humez.phaire.console.domain.shared.DomainException;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.config.Customizer.withDefaults;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Contrat d'erreurs de l'API (ADR-014) : statut HTTP + {@code code} stable, au format problem+json. */
@WebMvcTest(AgentController.class)
@Import(AgentControllerErrorsTest.TestSecurityConfig.class)
class AgentControllerErrorsTest {

    @TestConfiguration
    @EnableWebSecurity
    static class TestSecurityConfig {
        @Bean
        SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
            http.csrf(c -> c.disable())
                .authorizeHttpRequests(a -> a.anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(withDefaults()));
            return http.build();
        }

        @Bean
        JwtDecoder jwtDecoder() {
            return token -> { throw new UnsupportedOperationException("use jwt() post-processor"); };
        }
    }

    private static final String VALID_BODY = """
            {"technicalId":"invoice-reminders","name":"Invoice reminders",
             "environment":"DEV","riskLevel":"LOW","aiActClassification":"NONE",
             "logMode":"FULL","logRetentionDays":90}
            """;

    @Autowired MockMvc mvc;

    @MockitoBean CreateAgentUseCase create;
    @MockitoBean ListAgentsUseCase list;
    @MockitoBean GetAgentUseCase get;
    @MockitoBean GetAgentByTechnicalIdUseCase getByTechnicalId;
    @MockitoBean UpdateAgentUseCase update;
    @MockitoBean ApproveAgentUseCase approve;
    @MockitoBean PromoteAgentUseCase promote;
    @MockitoBean SuspendAgentUseCase suspend;
    @MockitoBean AgentRepository repository;

    @Test
    void unknownAgent_returns404WithCode() throws Exception {
        when(get.execute("missing")).thenReturn(Optional.empty());

        mvc.perform(get("/api/agents/missing").with(jwt()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType("application/problem+json"))
                .andExpect(jsonPath("$.code").value("agent.not-found"))
                .andExpect(jsonPath("$.params.id").value("missing"));
    }

    @Test
    void duplicateTechnicalId_returns409WithParams() throws Exception {
        when(create.execute(any())).thenThrow(DomainException.conflict(
                "agent.technical-id-taken", "already exists", Map.of("technicalId", "invoice-reminders")));

        mvc.perform(post("/api/agents").with(jwt())
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("agent.technical-id-taken"))
                .andExpect(jsonPath("$.params.technicalId").value("invoice-reminders"));
    }

    @Test
    void invalidTransition_returns422() throws Exception {
        when(promote.execute(anyString())).thenThrow(DomainException.ruleViolation(
                "agent.invalid-transition", "Only APPROVED agents can be promoted",
                Map.of("action", "promote", "status", "PROPOSED")));

        mvc.perform(post("/api/agents/a1/promote").with(jwt()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("agent.invalid-transition"))
                .andExpect(jsonPath("$.params.status").value("PROPOSED"));
    }

    @Test
    void missingRequiredFields_returns400ValidationFailedWithFields() throws Exception {
        mvc.perform(post("/api/agents").with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"technicalId\":\"\",\"logRetentionDays\":90}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation.failed"))
                .andExpect(jsonPath("$.params.fields").isArray())
                .andExpect(jsonPath("$.params.fields[?(@ == 'technicalId')]").exists())
                .andExpect(jsonPath("$.params.fields[?(@ == 'environment')]").exists());
    }

    @Test
    void malformedJson_returns400RequestInvalid() throws Exception {
        mvc.perform(post("/api/agents").with(jwt())
                        .contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("request.invalid"));
    }

    @Test
    void unexpectedError_returns500WithoutDetail() throws Exception {
        when(list.execute()).thenThrow(new IllegalStateException("db password=secret"));

        mvc.perform(get("/api/agents").with(jwt()))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("internal"))
                .andExpect(jsonPath("$.detail").doesNotExist());
    }

    @Test
    void withoutJwt_stillReturns401() throws Exception {
        mvc.perform(get("/api/agents"))
                .andExpect(status().isUnauthorized());
    }
}
