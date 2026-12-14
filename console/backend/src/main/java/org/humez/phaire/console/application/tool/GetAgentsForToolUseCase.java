package org.humez.phaire.console.application.tool;

import org.humez.phaire.console.domain.shared.DomainException;
import java.util.Map;

import org.humez.phaire.console.application.agent.ListAgentsUseCase;
import org.humez.phaire.console.domain.agent.model.Agent;
import org.humez.phaire.console.domain.tool.model.ToolId;
import org.humez.phaire.console.domain.tool.repository.ToolRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Retourne les agents dont la liste allowedTools contient le nom de ce tool. */
@Service
public class GetAgentsForToolUseCase {

    private final ToolRepository toolRepository;
    private final ListAgentsUseCase listAgents;

    public GetAgentsForToolUseCase(ToolRepository toolRepository, ListAgentsUseCase listAgents) {
        this.toolRepository = toolRepository;
        this.listAgents = listAgents;
    }

    @Transactional(readOnly = true)
    public List<Agent> execute(String toolId) {
        String toolName = toolRepository.findById(ToolId.of(toolId))
                .orElseThrow(() -> DomainException.notFound("tool.not-found", "Tool not found: " + toolId, Map.of("id", toolId)))
                .getName();
        return listAgents.execute().stream()
                .filter(a -> a.getAllowedTools().contains(toolName))
                .toList();
    }
}
