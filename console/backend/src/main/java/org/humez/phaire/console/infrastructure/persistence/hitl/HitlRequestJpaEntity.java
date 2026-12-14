package org.humez.phaire.console.infrastructure.persistence.hitl;

import org.humez.phaire.console.domain.hitl.model.HitlStatus;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "hitl_requests")
class HitlRequestJpaEntity {

    @Id
    UUID id;

    @Column(nullable = false)
    String agentNamespace;

    @Column(nullable = false)
    String agentServiceAccount;

    @Column(nullable = false)
    String toolName;

    @Column(nullable = false, columnDefinition = "TEXT")
    String argumentsJson;

    @Column(nullable = false)
    Instant createdAt;

    @Column(nullable = false)
    Instant expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    HitlStatus status;

    Instant decidedAt;
    String decidedBy;
    String rejectReason;

    String agentId;
    String environment;
    String riskLevel;
}
