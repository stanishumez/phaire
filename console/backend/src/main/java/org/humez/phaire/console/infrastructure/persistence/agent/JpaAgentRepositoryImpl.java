package org.humez.phaire.console.infrastructure.persistence.agent;

import org.humez.phaire.console.domain.agent.model.Agent;
import org.humez.phaire.console.domain.agent.model.AgentId;
import org.humez.phaire.console.domain.agent.repository.AgentRepository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface SpringDataAgentRepository extends JpaRepository<AgentJpaEntity, UUID> {
    boolean existsByTechnicalId(String technicalId);
    Optional<AgentJpaEntity> findByTechnicalId(String technicalId);
    Optional<AgentJpaEntity> findByServiceToken(String serviceToken);
}

@Repository
class JpaAgentRepositoryImpl implements AgentRepository {

    private final SpringDataAgentRepository spring;

    JpaAgentRepositoryImpl(SpringDataAgentRepository spring) {
        this.spring = spring;
    }

    @Override
    public Agent save(Agent a) {
        spring.save(toEntity(a));
        return a;
    }

    @Override
    public Optional<Agent> findById(AgentId id) {
        return spring.findById(id.value()).map(this::toDomain);
    }

    @Override
    public Optional<Agent> findByTechnicalId(String technicalId) {
        return spring.findByTechnicalId(technicalId).map(this::toDomain);
    }

    @Override
    public Optional<Agent> findByServiceToken(String serviceToken) {
        return spring.findByServiceToken(serviceToken).map(this::toDomain);
    }

    @Override
    public boolean existsByTechnicalId(String technicalId) {
        return spring.existsByTechnicalId(technicalId);
    }

    @Override
    public List<Agent> findAll() {
        return spring.findAll().stream().map(this::toDomain).toList();
    }

    private AgentJpaEntity toEntity(Agent a) {
        AgentJpaEntity e = new AgentJpaEntity();
        e.id = a.getId().value();
        e.technicalId = a.getTechnicalId();
        e.name = a.getName();
        e.description = a.getDescription();
        e.businessOwner = a.getBusinessOwner();
        e.technicalOwner = a.getTechnicalOwner();
        e.environment = a.getEnvironment();
        e.status = a.getStatus();
        e.riskLevel = a.getRiskLevel();
        e.aiActClassification = a.getAiActClassification();
        e.logMode = a.getLogMode();
        e.logRetentionDays = a.getLogRetentionDays();
        e.allowedTools = a.getAllowedTools();
        e.allowedModels = a.getAllowedModels();
        e.createdAt = a.getCreatedAt();
        e.updatedAt = a.getUpdatedAt();
        e.serviceToken = a.getServiceToken();
        return e;
    }

    private Agent toDomain(AgentJpaEntity e) {
        Agent a = new Agent(
                new AgentId(e.id),
                e.technicalId, e.name, e.description,
                e.businessOwner, e.technicalOwner,
                e.environment, e.riskLevel, e.aiActClassification,
                e.logMode, e.logRetentionDays,
                e.allowedTools, e.allowedModels,
                e.createdAt);
        a.restoreStatus(e.status);
        a.restoreServiceToken(e.serviceToken);
        a.restoreUpdatedAt(e.updatedAt);
        return a;
    }
}
