package org.humez.phaire.console.infrastructure.persistence.agent;

import org.humez.phaire.console.domain.agent.model.*;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "agents")
class AgentJpaEntity {

    @Id
    UUID id;

    @Column(nullable = false, unique = true)
    String technicalId;

    @Column(nullable = false)
    String name;

    @Column(columnDefinition = "TEXT")
    String description;

    String businessOwner;
    String technicalOwner;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    AgentEnvironment environment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    AgentStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    RiskLevel riskLevel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    AiActClassification aiActClassification;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    LogMode logMode;

    @Column(nullable = false)
    int logRetentionDays;

    @Convert(converter = StringListConverter.class)
    @Column(nullable = false, columnDefinition = "TEXT")
    List<String> allowedTools;

    @Convert(converter = StringListConverter.class)
    @Column(nullable = false, columnDefinition = "TEXT")
    List<String> allowedModels;

    @Column(nullable = false)
    Instant createdAt;

    @Column(nullable = false)
    Instant updatedAt;

    @Column(unique = true)
    String serviceToken;
}
