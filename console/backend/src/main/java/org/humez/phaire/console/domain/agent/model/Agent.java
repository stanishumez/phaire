package org.humez.phaire.console.domain.agent.model;

import org.humez.phaire.console.domain.shared.DomainException;
import java.util.Map;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Agrégat racine — agent IA enregistré dans le catalogue de gouvernance. */
public class Agent {

    private final AgentId id;
    private final Instant createdAt;

    private String technicalId;
    private String name;
    private String description;
    private String businessOwner;
    private String technicalOwner;
    private AgentEnvironment environment;
    private AgentStatus status;
    private RiskLevel riskLevel;
    private AiActClassification aiActClassification;
    private LogMode logMode;
    private int logRetentionDays;
    private List<String> allowedTools;
    private List<String> allowedModels;
    private Instant updatedAt;
    private String serviceToken; // null for UI-created agents, UUID for n8n-registered agents

    public Agent(
            AgentId id,
            String technicalId,
            String name,
            String description,
            String businessOwner,
            String technicalOwner,
            AgentEnvironment environment,
            RiskLevel riskLevel,
            AiActClassification aiActClassification,
            LogMode logMode,
            int logRetentionDays,
            List<String> allowedTools,
            List<String> allowedModels,
            Instant createdAt) {
        this.id = id;
        this.technicalId = technicalId;
        this.name = name;
        this.description = description;
        this.businessOwner = businessOwner;
        this.technicalOwner = technicalOwner;
        this.environment = environment;
        this.status = AgentStatus.PROPOSED;
        this.riskLevel = riskLevel;
        this.aiActClassification = aiActClassification;
        this.logMode = logMode;
        this.logRetentionDays = logRetentionDays;
        this.allowedTools = allowedTools;
        this.allowedModels = allowedModels;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    public void update(
            String name,
            String description,
            String businessOwner,
            String technicalOwner,
            AgentEnvironment environment,
            RiskLevel riskLevel,
            AiActClassification aiActClassification,
            LogMode logMode,
            int logRetentionDays,
            List<String> allowedTools,
            List<String> allowedModels) {
        assertNotArchived();
        this.name = name;
        this.description = description;
        this.businessOwner = businessOwner;
        this.technicalOwner = technicalOwner;
        this.environment = environment;
        this.riskLevel = riskLevel;
        this.aiActClassification = aiActClassification;
        this.logMode = logMode;
        this.logRetentionDays = logRetentionDays;
        this.allowedTools = allowedTools;
        this.allowedModels = allowedModels;
        this.updatedAt = Instant.now();
    }

    public void approve() {
        if (status != AgentStatus.PROPOSED) {
            throw DomainException.ruleViolation("agent.invalid-transition", "Only PROPOSED agents can be approved",
                    Map.of("action", "approve", "status", status.name()));
        }
        this.status = AgentStatus.APPROVED;
        this.updatedAt = Instant.now();
    }

    public void promoteToProduction() {
        if (status != AgentStatus.APPROVED) {
            throw DomainException.ruleViolation("agent.invalid-transition", "Only APPROVED agents can be promoted to PRODUCTION",
                    Map.of("action", "promote", "status", status.name()));
        }
        this.status = AgentStatus.PRODUCTION;
        this.updatedAt = Instant.now();
    }

    public void suspend() {
        assertNotArchived();
        this.status = AgentStatus.SUSPENDED;
        this.updatedAt = Instant.now();
    }

    public void archive() {
        this.status = AgentStatus.ARCHIVED;
        this.updatedAt = Instant.now();
    }

    private void assertNotArchived() {
        if (status == AgentStatus.ARCHIVED) {
            throw DomainException.ruleViolation("agent.archived", "Archived agents cannot be modified", Map.of());
        }
    }

    /** Generate a service token if none exists. Idempotent — does not overwrite an existing token. */
    public void ensureServiceToken() {
        if (this.serviceToken == null) {
            this.serviceToken = UUID.randomUUID().toString();
            this.updatedAt = Instant.now();
        }
    }

    /** Restore service token from persistence. */
    public void restoreServiceToken(String serviceToken) {
        this.serviceToken = serviceToken;
    }

    // Reconstruit depuis la persistance : sans cela, updatedAt retomberait sur createdAt à chaque lecture.
    public void restoreUpdatedAt(Instant updatedAt) {
        if (updatedAt != null) this.updatedAt = updatedAt;
    }

    // Reconstruit depuis la persistance (statut explicite)
    public void restoreStatus(AgentStatus status) {
        this.status = status;
    }

    public AgentId getId()                          { return id; }
    public String getTechnicalId()                  { return technicalId; }
    public String getName()                         { return name; }
    public String getDescription()                  { return description; }
    public String getBusinessOwner()                { return businessOwner; }
    public String getTechnicalOwner()               { return technicalOwner; }
    public AgentEnvironment getEnvironment()        { return environment; }
    public AgentStatus getStatus()                  { return status; }
    public RiskLevel getRiskLevel()                 { return riskLevel; }
    public AiActClassification getAiActClassification() { return aiActClassification; }
    public LogMode getLogMode()                     { return logMode; }
    public int getLogRetentionDays()                { return logRetentionDays; }
    public List<String> getAllowedTools()            { return allowedTools; }
    public List<String> getAllowedModels()           { return allowedModels; }
    public Instant getCreatedAt()                   { return createdAt; }
    public Instant getUpdatedAt()                   { return updatedAt; }
    public String getServiceToken()                 { return serviceToken; }
}
