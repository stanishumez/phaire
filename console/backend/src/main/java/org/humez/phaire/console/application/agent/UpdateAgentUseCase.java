package org.humez.phaire.console.application.agent;

import org.humez.phaire.console.domain.shared.DomainException;
import java.util.Map;

import org.humez.phaire.console.domain.agent.model.*;
import org.humez.phaire.console.domain.agent.repository.AgentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UpdateAgentUseCase {

    private final AgentRepository repository;

    public UpdateAgentUseCase(AgentRepository repository) {
        this.repository = repository;
    }

    public record Command(
            String id,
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
            List<String> allowedModels) {}

    @Transactional
    public Agent execute(Command cmd) {
        Agent agent = repository.findById(AgentId.of(cmd.id()))
                .orElseThrow(() -> DomainException.notFound("agent.not-found", "Agent not found: " + cmd.id(), Map.of("id", cmd.id())));
        agent.update(
                cmd.name(), cmd.description(),
                cmd.businessOwner(), cmd.technicalOwner(),
                cmd.environment(), cmd.riskLevel(),
                cmd.aiActClassification(), cmd.logMode(),
                cmd.logRetentionDays(), cmd.allowedTools(), cmd.allowedModels());
        return repository.save(agent);
    }
}
