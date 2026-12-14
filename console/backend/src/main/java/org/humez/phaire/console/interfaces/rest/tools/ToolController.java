package org.humez.phaire.console.interfaces.rest.tools;

import org.humez.phaire.console.domain.shared.DomainException;
import java.util.Map;

import org.humez.phaire.console.application.tool.*;
import org.humez.phaire.console.domain.agent.model.Agent;
import org.humez.phaire.console.domain.agent.model.RiskLevel;
import org.humez.phaire.console.domain.tool.model.Tool;
import org.humez.phaire.console.domain.tool.model.ToolCategory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/tools")
public class ToolController {

    private final CreateToolUseCase create;
    private final ListToolsUseCase list;
    private final GetToolUseCase get;
    private final UpdateToolUseCase update;
    private final SetToolStateUseCase setState;
    private final GetAgentsForToolUseCase agentsForTool;

    public ToolController(
            CreateToolUseCase create,
            ListToolsUseCase list,
            GetToolUseCase get,
            UpdateToolUseCase update,
            SetToolStateUseCase setState,
            GetAgentsForToolUseCase agentsForTool) {
        this.create = create;
        this.list = list;
        this.get = get;
        this.update = update;
        this.setState = setState;
        this.agentsForTool = agentsForTool;
    }

    // ── DTOs ──────────────────────────────────────────────────────────────────

    record CreateToolRequest(
            @NotBlank String name,
            @NotBlank String mcpServer,
            String description,
            @NotNull ToolCategory category,
            @NotNull RiskLevel riskLevel,
            boolean requiresSecret,
            boolean hitlByDefault,
            String inputSchema,
            String outputSchema,
            String upstreamUrl,
            String secretVaultPath,
            String secretVaultKey,
            String secretParamName) {

        Tool.GatewayRouting routing() {
            return new Tool.GatewayRouting(upstreamUrl, secretVaultPath, secretVaultKey, secretParamName);
        }
    }

    record UpdateToolRequest(
            @NotBlank String mcpServer,
            String description,
            @NotNull ToolCategory category,
            @NotNull RiskLevel riskLevel,
            boolean requiresSecret,
            boolean hitlByDefault,
            String inputSchema,
            String outputSchema,
            String upstreamUrl,
            String secretVaultPath,
            String secretVaultKey,
            String secretParamName) {

        Tool.GatewayRouting routing() {
            return new Tool.GatewayRouting(upstreamUrl, secretVaultPath, secretVaultKey, secretParamName);
        }
    }

    record ToolDto(
            String id,
            String name,
            String mcpServer,
            String description,
            ToolCategory category,
            RiskLevel riskLevel,
            boolean requiresSecret,
            boolean hitlByDefault,
            boolean enabled,
            String inputSchema,
            String outputSchema,
            String upstreamUrl,
            String secretVaultPath,
            String secretVaultKey,
            String secretParamName,
            Instant createdAt,
            Instant updatedAt) {

        static ToolDto from(Tool t) {
            return new ToolDto(
                    t.getId().toString(),
                    t.getName(), t.getMcpServer(), t.getDescription(),
                    t.getCategory(), t.getRiskLevel(),
                    t.isRequiresSecret(), t.isHitlByDefault(), t.isEnabled(),
                    t.getInputSchema(), t.getOutputSchema(),
                    t.getRouting().upstreamUrl(), t.getRouting().secretVaultPath(),
                    t.getRouting().secretVaultKey(), t.getRouting().secretParamName(),
                    t.getCreatedAt(), t.getUpdatedAt());
        }
    }

    record AgentSummary(String id, String technicalId, String name, String status) {
        static AgentSummary from(Agent a) {
            return new AgentSummary(a.getId().toString(), a.getTechnicalId(), a.getName(), a.getStatus().name());
        }
    }

    // ── Endpoints ─────────────────────────────────────────────────────────────

    @GetMapping
    public List<ToolDto> listAll() {
        return list.execute().stream().map(ToolDto::from).toList();
    }

    @PostMapping
    public ResponseEntity<ToolDto> createTool(@Valid @RequestBody CreateToolRequest body) {
        Tool tool = create.execute(new CreateToolUseCase.Command(
                body.name(), body.mcpServer(), body.description(),
                body.category(), body.riskLevel(),
                body.requiresSecret(), body.hitlByDefault(),
                body.inputSchema(), body.outputSchema(), body.routing()));
        return ResponseEntity
                .created(URI.create("/api/tools/" + tool.getId()))
                .body(ToolDto.from(tool));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ToolDto> getTool(@PathVariable String id) {
        return get.execute(id)
                .map(t -> ResponseEntity.ok(ToolDto.from(t)))
                .orElseThrow(() -> DomainException.notFound("tool.not-found", "Tool not found: " + id, Map.of("id", id)));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ToolDto> updateTool(
            @PathVariable String id,
            @Valid @RequestBody UpdateToolRequest body) {
        Tool tool = update.execute(new UpdateToolUseCase.Command(
                id, body.mcpServer(), body.description(),
                body.category(), body.riskLevel(),
                body.requiresSecret(), body.hitlByDefault(),
                body.inputSchema(), body.outputSchema(), body.routing()));
        return ResponseEntity.ok(ToolDto.from(tool));
    }

    @PostMapping("/{id}/disable")
    public ResponseEntity<ToolDto> disableTool(@PathVariable String id) {
        return ResponseEntity.ok(ToolDto.from(setState.execute(id, SetToolStateUseCase.Action.DISABLE)));
    }

    @PostMapping("/{id}/enable")
    public ResponseEntity<ToolDto> enableTool(@PathVariable String id) {
        return ResponseEntity.ok(ToolDto.from(setState.execute(id, SetToolStateUseCase.Action.ENABLE)));
    }

    @PostMapping("/{id}/force-hitl")
    public ResponseEntity<ToolDto> forceHitl(@PathVariable String id) {
        return ResponseEntity.ok(ToolDto.from(setState.execute(id, SetToolStateUseCase.Action.FORCE_HITL)));
    }

    @GetMapping("/{id}/agents")
    public List<AgentSummary> getAgentsForTool(@PathVariable String id) {
        return agentsForTool.execute(id).stream().map(AgentSummary::from).toList();
    }
}
