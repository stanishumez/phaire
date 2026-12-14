package org.humez.phaire.console.application.agent;

import org.humez.phaire.console.domain.shared.DomainException;
import java.util.Map;

import org.humez.phaire.console.domain.agent.model.Agent;
import org.humez.phaire.console.domain.agent.model.AgentId;
import org.humez.phaire.console.domain.agent.repository.AgentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PromoteAgentUseCase {

    private final AgentRepository repository;

    public PromoteAgentUseCase(AgentRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public Agent execute(String id) {
        Agent agent = repository.findById(AgentId.of(id))
                .orElseThrow(() -> DomainException.notFound("agent.not-found", "Agent not found: " + id, Map.of("id", id)));
        agent.promoteToProduction();
        return repository.save(agent);
    }
}
