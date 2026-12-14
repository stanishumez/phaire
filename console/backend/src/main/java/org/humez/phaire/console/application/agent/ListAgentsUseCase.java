package org.humez.phaire.console.application.agent;

import org.humez.phaire.console.domain.agent.model.Agent;
import org.humez.phaire.console.domain.agent.repository.AgentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ListAgentsUseCase {

    private final AgentRepository repository;

    public ListAgentsUseCase(AgentRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<Agent> execute() {
        return repository.findAll();
    }
}
