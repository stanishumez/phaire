package org.humez.phaire.console.application.dpo;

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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DpoAgentUseCaseTest {

    @Mock AgentRepository agentRepository;
    @Mock HitlRequestRepository hitlRepository;

    DpoAgentUseCase useCase;

    private static final String AGENT_UUID = "00000000-0000-0000-0000-000000000001";
    private static final String HITL_UUID  = "00000000-0000-0000-0001-000000000001";

    @BeforeEach
    void setUp() {
        useCase = new DpoAgentUseCase(agentRepository, hitlRepository);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private Agent agent() {
        return new Agent(
                AgentId.of(AGENT_UUID), "tech-id", "Agent Alpha", "desc",
                "biz@corp.fr", "tech@corp.fr", AgentEnvironment.PRODUCTION,
                RiskLevel.LOW, AiActClassification.NONE, LogMode.FULL,
                90, List.of(), List.of(), Instant.now());
    }

    private HitlRequest pendingHitl() {
        return new HitlRequest(
                HitlRequestId.of(HITL_UUID),
                "agents", "tech-id", "admin__purge", "{}",
                Instant.now(), Instant.now().plusSeconds(600),
                AGENT_UUID, "PRODUCTION", "LOW");
    }

    // ── listPrivacyConfig ─────────────────────────────────────────────────────

    @Test
    void listPrivacyConfig_returnsEntriesWithHitlCount() {
        when(agentRepository.findAll()).thenReturn(List.of(agent()));
        when(hitlRepository.countByAgentId(AGENT_UUID)).thenReturn(5L);

        List<DpoAgentUseCase.AgentPrivacyEntry> entries = useCase.listPrivacyConfig();

        assertThat(entries).hasSize(1);
        DpoAgentUseCase.AgentPrivacyEntry e = entries.get(0);
        assertThat(e.id()).isEqualTo(AGENT_UUID);
        assertThat(e.name()).isEqualTo("Agent Alpha");
        assertThat(e.logMode()).isEqualTo("FULL");
        assertThat(e.logRetentionDays()).isEqualTo(90);
        assertThat(e.businessOwner()).isEqualTo("biz@corp.fr");
        assertThat(e.hitlCount()).isEqualTo(5L);
    }

    @Test
    void listPrivacyConfig_emptyRepository_returnsEmptyList() {
        when(agentRepository.findAll()).thenReturn(List.of());

        assertThat(useCase.listPrivacyConfig()).isEmpty();
        verify(hitlRepository, never()).countByAgentId(anyString());
    }

    // ── exportHitlCsv ─────────────────────────────────────────────────────────

    @Test
    void exportHitlCsv_startsWithBomAndHeader() {
        when(hitlRepository.findByAgentId(AGENT_UUID)).thenReturn(List.of());

        String csv = useCase.exportHitlCsv(AGENT_UUID);

        assertThat(csv).startsWith("﻿");
        assertThat(csv).contains("id,requestedAt,agentNamespace,agentServiceAccount,toolName");
    }

    @Test
    void exportHitlCsv_emptyResult_onlyHeaderLine() {
        when(hitlRepository.findByAgentId(AGENT_UUID)).thenReturn(List.of());

        String csv = useCase.exportHitlCsv(AGENT_UUID);

        assertThat(csv.lines().count()).isEqualTo(1);
    }

    @Test
    void exportHitlCsv_pendingRequest_containsExpectedFields() {
        when(hitlRepository.findByAgentId(AGENT_UUID)).thenReturn(List.of(pendingHitl()));

        String csv = useCase.exportHitlCsv(AGENT_UUID);

        assertThat(csv).contains(HITL_UUID);
        assertThat(csv).contains("admin__purge");
        assertThat(csv).contains("PENDING");
        assertThat(csv).contains("PRODUCTION");
    }

    @Test
    void exportHitlCsv_rejectedWithComma_escapesField() {
        HitlRequest r = pendingHitl();
        r.reject("operator", "risk level, too high");
        when(hitlRepository.findByAgentId(AGENT_UUID)).thenReturn(List.of(r));

        String csv = useCase.exportHitlCsv(AGENT_UUID);

        assertThat(csv).contains("\"risk level, too high\"");
    }

    // ── purgeHitlData ─────────────────────────────────────────────────────────

    @Test
    void purgeHitlData_delegatesToRepository() {
        when(hitlRepository.deleteByAgentId(AGENT_UUID)).thenReturn(7);

        int deleted = useCase.purgeHitlData(AGENT_UUID);

        assertThat(deleted).isEqualTo(7);
        verify(hitlRepository).deleteByAgentId(AGENT_UUID);
    }

    @Test
    void purgeHitlData_nothingToDelete_returnsZero() {
        when(hitlRepository.deleteByAgentId(AGENT_UUID)).thenReturn(0);

        assertThat(useCase.purgeHitlData(AGENT_UUID)).isZero();
    }
}
