package org.humez.phaire.console.application.admin;

import org.humez.phaire.console.domain.agent.model.*;
import org.humez.phaire.console.domain.agent.repository.AgentRepository;
import org.humez.phaire.console.domain.tool.model.Tool;
import org.humez.phaire.console.domain.tool.model.ToolCategory;
import org.humez.phaire.console.domain.tool.model.ToolId;
import org.humez.phaire.console.domain.tool.repository.ToolRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KillSwitchUseCaseTest {

    @Mock AgentRepository agentRepository;
    @Mock ToolRepository toolRepository;

    KillSwitchUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new KillSwitchUseCase(agentRepository, toolRepository);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static final String[] AGENT_IDS = {
        "00000000-0000-0000-0000-000000000001",
        "00000000-0000-0000-0000-000000000002",
        "00000000-0000-0000-0000-000000000003",
        "00000000-0000-0000-0000-000000000004",
    };
    private static final String[] TOOL_IDS = {
        "00000000-0000-0000-0001-000000000001",
        "00000000-0000-0000-0001-000000000002",
        "00000000-0000-0000-0001-000000000003",
    };

    private Agent agentWithStatus(int idx, AgentStatus status) {
        Agent a = new Agent(
                AgentId.of(AGENT_IDS[idx]), "tech-" + idx, "Agent " + idx, "desc",
                "owner", "tech", AgentEnvironment.PRODUCTION,
                RiskLevel.LOW, AiActClassification.NONE, LogMode.FULL,
                30, List.of(), List.of(), Instant.now());
        a.restoreStatus(status);
        return a;
    }

    private Tool enabledTool(int idx) {
        return new Tool(ToolId.of(TOOL_IDS[idx]), "tool-" + idx, "mcp", "desc",
                ToolCategory.READ, RiskLevel.LOW, false, false, null, null, Instant.now());
    }

    private Tool disabledTool(int idx) {
        Tool t = enabledTool(idx);
        t.disable();
        return t;
    }

    // ── Tests ─────────────────────────────────────────────────────────────────

    @Test
    void execute_suspendsApprovedAndProductionAgentsOnly() {
        Agent approved   = agentWithStatus(0, AgentStatus.APPROVED);
        Agent production = agentWithStatus(1, AgentStatus.PRODUCTION);
        Agent proposed   = agentWithStatus(2, AgentStatus.PROPOSED);
        Agent suspended  = agentWithStatus(3, AgentStatus.SUSPENDED);

        when(agentRepository.findAll()).thenReturn(List.of(approved, production, proposed, suspended));
        when(agentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(toolRepository.findAll()).thenReturn(List.of());

        KillSwitchUseCase.Result result = useCase.execute();

        assertThat(result.suspendedAgents()).isEqualTo(2);
        assertThat(approved.getStatus()).isEqualTo(AgentStatus.SUSPENDED);
        assertThat(production.getStatus()).isEqualTo(AgentStatus.SUSPENDED);
        assertThat(proposed.getStatus()).isEqualTo(AgentStatus.PROPOSED);
        assertThat(suspended.getStatus()).isEqualTo(AgentStatus.SUSPENDED);
    }

    @Test
    void execute_disablesEnabledToolsOnly() {
        Tool enabled1 = enabledTool(0);
        Tool enabled2 = enabledTool(1);
        Tool disabled = disabledTool(2);

        when(agentRepository.findAll()).thenReturn(List.of());
        when(toolRepository.findAll()).thenReturn(List.of(enabled1, enabled2, disabled));
        when(toolRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        KillSwitchUseCase.Result result = useCase.execute();

        assertThat(result.disabledTools()).isEqualTo(2);
        assertThat(enabled1.isEnabled()).isFalse();
        assertThat(enabled2.isEnabled()).isFalse();
        assertThat(disabled.isEnabled()).isFalse();
    }

    @Test
    void execute_withNoActiveAgentsOrTools_returnsZeroCounts() {
        when(agentRepository.findAll()).thenReturn(List.of(agentWithStatus(0, AgentStatus.PROPOSED)));
        when(toolRepository.findAll()).thenReturn(List.of(disabledTool(0)));

        KillSwitchUseCase.Result result = useCase.execute();

        assertThat(result.suspendedAgents()).isZero();
        assertThat(result.disabledTools()).isZero();
        verify(agentRepository, never()).save(any());
        verify(toolRepository, never()).save(any());
    }

    @Test
    void execute_withEmptyRepositories_returnsZeroCounts() {
        when(agentRepository.findAll()).thenReturn(List.of());
        when(toolRepository.findAll()).thenReturn(List.of());

        KillSwitchUseCase.Result result = useCase.execute();

        assertThat(result.suspendedAgents()).isZero();
        assertThat(result.disabledTools()).isZero();
    }
}
