package org.humez.phaire.console.domain.agent.repository;

import org.humez.phaire.console.domain.agent.model.Agent;
import org.humez.phaire.console.domain.agent.model.AgentId;

import java.util.List;
import java.util.Optional;


public interface AgentRepository {
    Agent save(Agent agent);
    Optional<Agent> findById(AgentId id);
    Optional<Agent> findByTechnicalId(String technicalId);
    boolean existsByTechnicalId(String technicalId);
    Optional<Agent> findByServiceToken(String serviceToken);
    List<Agent> findAll();
}
