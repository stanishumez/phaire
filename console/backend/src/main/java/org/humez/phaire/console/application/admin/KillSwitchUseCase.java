package org.humez.phaire.console.application.admin;

import org.humez.phaire.console.domain.agent.model.AgentStatus;
import org.humez.phaire.console.domain.agent.repository.AgentRepository;
import org.humez.phaire.console.domain.tool.repository.ToolRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class KillSwitchUseCase {

    private static final Logger log = LoggerFactory.getLogger(KillSwitchUseCase.class);

    private final AgentRepository agentRepository;
    private final ToolRepository toolRepository;

    public KillSwitchUseCase(AgentRepository agentRepository, ToolRepository toolRepository) {
        this.agentRepository = agentRepository;
        this.toolRepository = toolRepository;
    }

    public record Result(int suspendedAgents, int disabledTools) {}

    @Transactional
    public Result execute() {
        int suspendedAgents = agentRepository.findAll().stream()
                .filter(a -> a.getStatus() == AgentStatus.PRODUCTION || a.getStatus() == AgentStatus.APPROVED)
                .mapToInt(a -> { a.suspend(); agentRepository.save(a); return 1; })
                .sum();

        int disabledTools = toolRepository.findAll().stream()
                .filter(t -> t.isEnabled())
                .mapToInt(t -> { t.disable(); toolRepository.save(t); return 1; })
                .sum();

        log.warn("KILL SWITCH activated: {} agents suspended, {} tools disabled", suspendedAgents, disabledTools);
        return new Result(suspendedAgents, disabledTools);
    }
}
