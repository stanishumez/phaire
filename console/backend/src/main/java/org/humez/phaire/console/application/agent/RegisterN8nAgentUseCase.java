package org.humez.phaire.console.application.agent;

import org.humez.phaire.console.domain.agent.model.*;
import org.humez.phaire.console.domain.agent.repository.AgentRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Idempotent agent registration from n8n workflows.
 * Creates the agent if unknown, updates its metadata otherwise.
 * Always ensures a service token exists and returns it.
 */
@Service
public class RegisterN8nAgentUseCase {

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

    public record Result(String agentId, AgentStatus status, String serviceToken) {}

    private final AgentRepository repository;

    public RegisterN8nAgentUseCase(AgentRepository repository) {
        this.repository = repository;
    }

    public Result execute(Command cmd) {
        Optional<Agent> existing = repository.findByTechnicalId(cmd.technicalId());

        Agent agent;
        if (existing.isPresent()) {
            agent = existing.get();
            agent.update(cmd.name(), cmd.description(),
                    cmd.businessOwner(), cmd.technicalOwner(),
                    cmd.environment(), cmd.riskLevel(), cmd.aiActClassification(),
                    cmd.logMode(), cmd.logRetentionDays(),
                    cmd.allowedTools(), cmd.allowedModels());
        } else {
            agent = new Agent(
                    AgentId.generate(),
                    cmd.technicalId(), cmd.name(), cmd.description(),
                    cmd.businessOwner(), cmd.technicalOwner(),
                    cmd.environment(), cmd.riskLevel(), cmd.aiActClassification(),
                    cmd.logMode(), cmd.logRetentionDays(),
                    cmd.allowedTools(), cmd.allowedModels(),
                    Instant.now());
        }

        agent.ensureServiceToken();
        repository.save(agent);

        return new Result(agent.getId().toString(), agent.getStatus(), agent.getServiceToken());
    }
}
