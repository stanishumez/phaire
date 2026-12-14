package org.humez.phaire.console.domain.hitl.model;

import org.humez.phaire.console.domain.shared.DomainException;
import java.util.Map;

import java.time.Instant;

/** Agrégat racine — demande d'approbation humaine pour un appel d'outil MCP. */
public class HitlRequest {

    private final HitlRequestId id;
    private final String agentNamespace;
    private final String agentServiceAccount;
    private final String toolName;
    private final String argumentsJson;
    private final Instant createdAt;
    private final Instant expiresAt;
    // Enrichissement catalogue (nullable — absent en legacy / dev local)
    private final String agentId;
    private final String environment;
    private final String riskLevel;

    private HitlStatus status;
    private Instant decidedAt;
    private String decidedBy;
    private String rejectReason;

    public HitlRequest(
            HitlRequestId id,
            String agentNamespace,
            String agentServiceAccount,
            String toolName,
            String argumentsJson,
            Instant createdAt,
            Instant expiresAt,
            String agentId,
            String environment,
            String riskLevel) {
        this.id = id;
        this.agentNamespace = agentNamespace;
        this.agentServiceAccount = agentServiceAccount;
        this.toolName = toolName;
        this.argumentsJson = argumentsJson;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.agentId = agentId;
        this.environment = environment;
        this.riskLevel = riskLevel;
        this.status = HitlStatus.PENDING;
    }

    public void approve(String decidedBy) {
        assertPending();
        this.status = HitlStatus.APPROVED;
        this.decidedAt = Instant.now();
        this.decidedBy = decidedBy;
    }

    public void reject(String decidedBy, String reason) {
        assertPending();
        this.status = HitlStatus.REJECTED;
        this.decidedAt = Instant.now();
        this.decidedBy = decidedBy;
        this.rejectReason = reason;
    }

    public void expire() {
        if (status == HitlStatus.PENDING) {
            this.status = HitlStatus.EXPIRED;
            this.decidedAt = Instant.now();
        }
    }

    private void assertPending() {
        if (status != HitlStatus.PENDING) {
            throw DomainException.conflict("hitl.already-decided", "Request " + id + " is already " + status,
                    Map.of("status", status.name()));
        }
    }

    public HitlRequestId getId()             { return id; }
    public String getAgentNamespace()        { return agentNamespace; }
    public String getAgentServiceAccount()   { return agentServiceAccount; }
    public String getToolName()              { return toolName; }
    public String getArgumentsJson()         { return argumentsJson; }
    public Instant getCreatedAt()            { return createdAt; }
    public Instant getExpiresAt()            { return expiresAt; }
    public String getAgentId()               { return agentId; }
    public String getEnvironment()           { return environment; }
    public String getRiskLevel()             { return riskLevel; }
    public HitlStatus getStatus()            { return status; }
    public Instant getDecidedAt()            { return decidedAt; }
    public String getDecidedBy()             { return decidedBy; }
    public String getRejectReason()          { return rejectReason; }
}
