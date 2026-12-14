package org.humez.phaire.console.application.agent;

import org.humez.phaire.console.domain.shared.DomainException;
import java.util.Map;

import org.humez.phaire.console.domain.agent.model.*;
import org.humez.phaire.console.domain.agent.repository.AgentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class CreateAgentUseCase {

    private final AgentRepository repository;

    public CreateAgentUseCase(AgentRepository repository) {
        this.repository = repository;
    }

    public record Command(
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
            List<String> allowedModels) {}

    @Transactional
    public Agent execute(Command cmd) {
        if (repository.existsByTechnicalId(cmd.technicalId())) {
            throw DomainException.conflict("agent.technical-id-taken",
                    "An agent with technicalId '" + cmd.technicalId() + "' already exists",
                    Map.of("technicalId", cmd.technicalId()));
        }
        Agent agent = new Agent(
                AgentId.generate(),
                cmd.technicalId(),
                cmd.name(),
                cmd.description(),
                cmd.businessOwner(),
                cmd.technicalOwner(),
                cmd.environment(),
                cmd.riskLevel(),
                cmd.aiActClassification(),
                cmd.logMode(),
                cmd.logRetentionDays(),
                cmd.allowedTools(),
                cmd.allowedModels(),
                Instant.now());
        return repository.save(agent);
    }
}
