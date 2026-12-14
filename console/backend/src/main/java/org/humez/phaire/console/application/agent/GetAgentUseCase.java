package org.humez.phaire.console.application.agent;

import org.humez.phaire.console.domain.agent.model.Agent;
import org.humez.phaire.console.domain.agent.model.AgentId;
import org.humez.phaire.console.domain.agent.repository.AgentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class GetAgentUseCase {

    private final AgentRepository repository;

    public GetAgentUseCase(AgentRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Optional<Agent> execute(String id) {
        return repository.findById(AgentId.of(id));
    }
}
