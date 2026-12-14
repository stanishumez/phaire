package org.humez.phaire.console.application.tool;

import org.humez.phaire.console.domain.shared.DomainException;
import java.util.Map;

import org.humez.phaire.console.domain.agent.model.RiskLevel;
import org.humez.phaire.console.domain.tool.model.Tool;
import org.humez.phaire.console.domain.tool.model.ToolCategory;
import org.humez.phaire.console.domain.tool.model.ToolId;
import org.humez.phaire.console.domain.tool.repository.ToolRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UpdateToolUseCase {

    private final ToolRepository repository;

    public UpdateToolUseCase(ToolRepository repository) {
        this.repository = repository;
    }

    public record Command(
            String id,
            String mcpServer,
            String description,
            ToolCategory category,
            RiskLevel riskLevel,
            boolean requiresSecret,
            boolean hitlByDefault,
            String inputSchema,
            String outputSchema,
            Tool.GatewayRouting routing) {}

    @Transactional
    public Tool execute(Command cmd) {
        Tool tool = repository.findById(ToolId.of(cmd.id()))
                .orElseThrow(() -> DomainException.notFound("tool.not-found", "Tool not found: " + cmd.id(), Map.of("id", cmd.id())));
        tool.update(cmd.mcpServer(), cmd.description(), cmd.category(), cmd.riskLevel(),
                cmd.requiresSecret(), cmd.hitlByDefault(), cmd.inputSchema(), cmd.outputSchema());
        tool.configureRouting(cmd.routing());
        return repository.save(tool);
    }
}
