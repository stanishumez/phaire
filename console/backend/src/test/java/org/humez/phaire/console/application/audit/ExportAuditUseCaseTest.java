package org.humez.phaire.console.application.audit;

import org.humez.phaire.console.domain.agent.model.*;
import org.humez.phaire.console.domain.agent.repository.AgentRepository;
import org.humez.phaire.console.domain.hitl.model.HitlRequest;
import org.humez.phaire.console.domain.hitl.model.HitlRequestId;
import org.humez.phaire.console.domain.hitl.repository.HitlRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExportAuditUseCaseTest {

    @Mock HitlRequestRepository hitlRepository;
    @Mock AgentRepository agentRepository;

    ExportAuditUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new ExportAuditUseCase(hitlRepository, agentRepository);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private HitlRequest pendingHitl(String id) {
        return new HitlRequest(
                HitlRequestId.of(id),
                "agents", "demo-agent", "admin__purge", "{}",
                Instant.now(), Instant.now().plusSeconds(600),
                null, null, null);
    }

    private Agent agent(String uuid, String label) {
        Agent a = new Agent(
                AgentId.of(uuid), "tech-" + label, "Agent " + label, "desc",
                "biz-owner", "tech-owner", AgentEnvironment.PRODUCTION,
                RiskLevel.LOW, AiActClassification.NONE, LogMode.FULL,
                30, List.of("tool-a", "tool-b"), List.of("gemini-flash"),
                Instant.now());
        a.approve();
        return a;
    }

    // ── HITL CSV ──────────────────────────────────────────────────────────────

    @Test
    void exportHitlCsv_startsWithBomAndHeader() {
        when(hitlRepository.findByCreatedAtBetween(any(), any())).thenReturn(List.of());

        String csv = useCase.exportHitlCsv(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31));

        assertThat(csv).startsWith("﻿");
        assertThat(csv).contains("id,requestedAt,agentId,agentNamespace,agentServiceAccount,toolName");
    }

    @Test
    void exportHitlCsv_pendingRequest_containsExpectedFields() {
        HitlRequest r = pendingHitl("00000000-0000-0000-0000-000000000001");
        when(hitlRepository.findByCreatedAtBetween(any(), any())).thenReturn(List.of(r));

        String csv = useCase.exportHitlCsv(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31));

        assertThat(csv).contains("00000000-0000-0000-0000-000000000001");
        assertThat(csv).contains("agents");
        assertThat(csv).contains("demo-agent");
        assertThat(csv).contains("admin__purge");
        assertThat(csv).contains("PENDING");
    }

    @Test
    void exportHitlCsv_approvedRequest_containsDecidedBy() {
        HitlRequest r = pendingHitl("00000000-0000-0000-0000-000000000002");
        r.approve("operator");
        when(hitlRepository.findByCreatedAtBetween(any(), any())).thenReturn(List.of(r));

        String csv = useCase.exportHitlCsv(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31));

        assertThat(csv).contains("APPROVED");
        assertThat(csv).contains("operator");
    }

    @Test
    void exportHitlCsv_rejectedWithCommaInReason_escapesField() {
        HitlRequest r = pendingHitl("00000000-0000-0000-0000-000000000003");
        r.reject("operator", "too risky, unauthorised");
        when(hitlRepository.findByCreatedAtBetween(any(), any())).thenReturn(List.of(r));

        String csv = useCase.exportHitlCsv(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31));

        assertThat(csv).contains("\"too risky, unauthorised\"");
    }

    @Test
    void exportHitlCsv_emptyResult_onlyHeaderLine() {
        when(hitlRepository.findByCreatedAtBetween(any(), any())).thenReturn(List.of());

        String csv = useCase.exportHitlCsv(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31));

        long lines = csv.lines().count();
        assertThat(lines).isEqualTo(1);
    }

    // ── Agents CSV ────────────────────────────────────────────────────────────

    @Test
    void exportAgentsCsv_startsWithBomAndHeader() {
        when(agentRepository.findAll()).thenReturn(List.of());

        String csv = useCase.exportAgentsCsv(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31));

        assertThat(csv).startsWith("﻿");
        assertThat(csv).contains("id,technicalId,name,status,environment");
    }

    @Test
    void exportAgentsCsv_agentUpdatedInRange_appearsInCsv() {
        Agent a = agent("00000000-0000-0000-0000-000000000001", "alpha");
        when(agentRepository.findAll()).thenReturn(List.of(a));

        String csv = useCase.exportAgentsCsv(
                LocalDate.now().minusDays(1),
                LocalDate.now().plusDays(1));

        assertThat(csv).contains("Agent alpha");
        assertThat(csv).contains("APPROVED");
        assertThat(csv).contains("tool-a;tool-b");
        assertThat(csv).contains("gemini-flash");
    }

    @Test
    void exportAgentsCsv_agentUpdatedOutsideRange_excludedFromCsv() {
        Agent a = agent("00000000-0000-0000-0000-000000000001", "alpha");
        when(agentRepository.findAll()).thenReturn(List.of(a));

        // Range entirely in the past
        String csv = useCase.exportAgentsCsv(
                LocalDate.of(2020, 1, 1),
                LocalDate.of(2020, 1, 2));

        long lines = csv.lines().count();
        assertThat(lines).isEqualTo(1); // header only
    }
}
