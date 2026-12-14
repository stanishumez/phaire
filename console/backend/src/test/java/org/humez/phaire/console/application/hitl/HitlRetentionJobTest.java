package org.humez.phaire.console.application.hitl;

import org.humez.phaire.console.domain.agent.model.*;
import org.humez.phaire.console.domain.agent.repository.AgentRepository;
import org.humez.phaire.console.domain.hitl.repository.HitlRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HitlRetentionJobTest {

    @Mock AgentRepository agentRepository;
    @Mock HitlRequestRepository hitlRepository;

    HitlRetentionJob job;

    private static final String AGENT_UUID = "00000000-0000-0000-0000-000000000001";

    @BeforeEach
    void setUp() {
        job = new HitlRetentionJob(agentRepository, hitlRepository);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private Agent agentWithRetention(int retentionDays) {
        return new Agent(
                AgentId.of(AGENT_UUID), "tech-id", "Agent Alpha", "desc",
                "biz", "tech", AgentEnvironment.PRODUCTION,
                RiskLevel.LOW, AiActClassification.NONE, LogMode.FULL,
                retentionDays, List.of(), List.of(), Instant.now());
    }

    // ── Tests ─────────────────────────────────────────────────────────────────

    @Test
    void execute_callsDeleteWithCutoffMatchingRetentionDays() {
        Agent agent = agentWithRetention(30);
        when(agentRepository.findAll()).thenReturn(List.of(agent));
        when(hitlRepository.deleteByAgentIdAndCreatedAtBefore(eq(AGENT_UUID), any())).thenReturn(3);

        Instant before = Instant.now().minus(30, ChronoUnit.DAYS);
        job.execute();
        Instant after = Instant.now().minus(30, ChronoUnit.DAYS);

        ArgumentCaptor<Instant> cutoffCaptor = ArgumentCaptor.forClass(Instant.class);
        verify(hitlRepository).deleteByAgentIdAndCreatedAtBefore(eq(AGENT_UUID), cutoffCaptor.capture());

        Instant capturedCutoff = cutoffCaptor.getValue();
        assertThat(capturedCutoff).isBetween(before, after);
    }

    @Test
    void execute_withNoAgents_doesNotCallDelete() {
        when(agentRepository.findAll()).thenReturn(List.of());

        job.execute();

        verify(hitlRepository, never()).deleteByAgentIdAndCreatedAtBefore(any(), any());
    }

    @Test
    void execute_withNothingToDelete_doesNotThrow() {
        when(agentRepository.findAll()).thenReturn(List.of(agentWithRetention(90)));
        when(hitlRepository.deleteByAgentIdAndCreatedAtBefore(any(), any())).thenReturn(0);

        job.execute(); // doit compléter sans exception
    }

    @Test
    void execute_multipleAgents_callsDeleteForEach() {
        Agent a1 = agentWithRetention(30);
        Agent a2 = new Agent(
                AgentId.of("00000000-0000-0000-0000-000000000002"),
                "tech-2", "Agent Beta", "desc",
                "biz", "tech", AgentEnvironment.STAGING,
                RiskLevel.LOW, AiActClassification.NONE, LogMode.METADATA_ONLY,
                7, List.of(), List.of(), Instant.now());

        when(agentRepository.findAll()).thenReturn(List.of(a1, a2));
        when(hitlRepository.deleteByAgentIdAndCreatedAtBefore(any(), any())).thenReturn(0);

        job.execute();

        verify(hitlRepository, times(2)).deleteByAgentIdAndCreatedAtBefore(any(), any());
    }

    @Test
    void execute_shorterRetention_producesMoreRecentCutoff() {
        Agent shortRetention = agentWithRetention(7);
        Agent longRetention = new Agent(
                AgentId.of("00000000-0000-0000-0000-000000000002"),
                "tech-2", "Agent Beta", "desc",
                "biz", "tech", AgentEnvironment.PRODUCTION,
                RiskLevel.LOW, AiActClassification.NONE, LogMode.FULL,
                365, List.of(), List.of(), Instant.now());

        when(agentRepository.findAll()).thenReturn(List.of(shortRetention, longRetention));
        when(hitlRepository.deleteByAgentIdAndCreatedAtBefore(any(), any())).thenReturn(0);

        job.execute();

        ArgumentCaptor<Instant> cutoffs = ArgumentCaptor.forClass(Instant.class);
        verify(hitlRepository, times(2)).deleteByAgentIdAndCreatedAtBefore(any(), cutoffs.capture());

        List<Instant> captured = cutoffs.getAllValues();
        // cutoff 7j est plus récent que cutoff 365j
        assertThat(captured.get(0)).isAfter(captured.get(1));
    }
}
