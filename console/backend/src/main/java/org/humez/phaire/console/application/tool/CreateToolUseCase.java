package org.humez.phaire.console.application.tool;

import org.humez.phaire.console.domain.shared.DomainException;
import java.util.Map;

import org.humez.phaire.console.domain.agent.model.RiskLevel;
import org.humez.phaire.console.domain.tool.model.*;
import org.humez.phaire.console.domain.tool.repository.ToolRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class CreateToolUseCase {

    private final ToolRepository repository;

    public CreateToolUseCase(ToolRepository repository) {
        this.repository = repository;
    }

    public record Command(
            String name,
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
        if (repository.existsByName(cmd.name())) {
            throw DomainException.conflict("tool.name-taken",
                    "A tool with name '" + cmd.name() + "' already exists",
                    Map.of("name", cmd.name()));
        }
        Tool tool = new Tool(
                ToolId.generate(),
                cmd.name(), cmd.mcpServer(), cmd.description(),
                cmd.category(), cmd.riskLevel(),
                cmd.requiresSecret(), cmd.hitlByDefault(),
                cmd.inputSchema(), cmd.outputSchema(),
                Instant.now());
        tool.configureRouting(cmd.routing());
        return repository.save(tool);
    }
}
