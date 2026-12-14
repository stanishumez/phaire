package org.humez.phaire.console.infrastructure.persistence.agent;

import org.humez.phaire.console.domain.agent.model.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class JpaAgentRepositoryImplTest {

    @Test
    void findAll_keepsStoredUpdatedAt() {
        AgentJpaEntity e = new AgentJpaEntity();
        e.id = UUID.randomUUID();
        e.technicalId = "demo";
        e.name = "Demo";
        e.environment = AgentEnvironment.PRODUCTION;
        e.status = AgentStatus.PRODUCTION;
        e.riskLevel = RiskLevel.LOW;
        e.aiActClassification = AiActClassification.NONE;
        e.logMode = LogMode.FULL;
        e.logRetentionDays = 30;
        e.allowedTools = List.of();
        e.allowedModels = List.of();
        e.createdAt = Instant.parse("2026-01-01T00:00:00Z");
        e.updatedAt = Instant.parse("2026-03-01T00:00:00Z");

        SpringDataAgentRepository spring = mock(SpringDataAgentRepository.class);
        when(spring.findAll()).thenReturn(List.of(e));

        Agent a = new JpaAgentRepositoryImpl(spring).findAll().getFirst();
        assertThat(a.getUpdatedAt()).isEqualTo(e.updatedAt);
    }
}
