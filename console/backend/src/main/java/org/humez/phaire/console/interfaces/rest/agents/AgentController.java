package org.humez.phaire.console.interfaces.rest.agents;

import org.humez.phaire.console.domain.shared.DomainException;
import java.util.Map;

import org.humez.phaire.console.application.agent.*;
import org.humez.phaire.console.domain.agent.model.*;
import org.humez.phaire.console.domain.agent.repository.AgentRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/agents")
public class AgentController {

    private final CreateAgentUseCase create;
    private final ListAgentsUseCase list;
    private final GetAgentUseCase get;
    private final GetAgentByTechnicalIdUseCase getByTechnicalId;
    private final UpdateAgentUseCase update;
    private final ApproveAgentUseCase approve;
    private final PromoteAgentUseCase promote;
    private final SuspendAgentUseCase suspend;
    private final AgentRepository repository;

    public AgentController(
            CreateAgentUseCase create,
            ListAgentsUseCase list,
            GetAgentUseCase get,
            GetAgentByTechnicalIdUseCase getByTechnicalId,
            UpdateAgentUseCase update,
            ApproveAgentUseCase approve,
            PromoteAgentUseCase promote,
            SuspendAgentUseCase suspend,
            AgentRepository repository) {
        this.create = create;
        this.list = list;
        this.get = get;
        this.getByTechnicalId = getByTechnicalId;
        this.update = update;
        this.approve = approve;
        this.promote = promote;
        this.suspend = suspend;
        this.repository = repository;
    }

    // ── DTOs ──────────────────────────────────────────────────────────────────

    record CreateAgentRequest(
            @NotBlank String technicalId,
            @NotBlank String name,
            String description,
            String businessOwner,
            String technicalOwner,
            @NotNull AgentEnvironment environment,
            @NotNull RiskLevel riskLevel,
            @NotNull AiActClassification aiActClassification,
            @NotNull LogMode logMode,
            @Min(1) int logRetentionDays,
            List<String> allowedTools,
            List<String> allowedModels) {}

    record UpdateAgentRequest(
            @NotBlank String name,
            String description,
            String businessOwner,
            String technicalOwner,
            @NotNull AgentEnvironment environment,
            @NotNull RiskLevel riskLevel,
            @NotNull AiActClassification aiActClassification,
            @NotNull LogMode logMode,
            @Min(1) int logRetentionDays,
            List<String> allowedTools,
            List<String> allowedModels) {}

    record AgentDto(
            String id,
            String technicalId,
            String name,
            String description,
            String businessOwner,
            String technicalOwner,
            AgentEnvironment environment,
            AgentStatus status,
            RiskLevel riskLevel,
            AiActClassification aiActClassification,
            LogMode logMode,
            int logRetentionDays,
            List<String> allowedTools,
            List<String> allowedModels,
            Instant createdAt,
            Instant updatedAt) {

        static AgentDto from(Agent a) {
            return new AgentDto(
                    a.getId().toString(),
                    a.getTechnicalId(), a.getName(), a.getDescription(),
                    a.getBusinessOwner(), a.getTechnicalOwner(),
                    a.getEnvironment(), a.getStatus(),
                    a.getRiskLevel(), a.getAiActClassification(),
                    a.getLogMode(), a.getLogRetentionDays(),
                    a.getAllowedTools(), a.getAllowedModels(),
                    a.getCreatedAt(), a.getUpdatedAt());
        }
    }

    /** Lightweight projection used by the MCP Gateway for agent resolution (no JWT required). */
    record AgentResolveDto(
            String agentId,
            String technicalId,
            AgentEnvironment environment,
            AgentStatus status,
            RiskLevel riskLevel,
            List<String> allowedTools,
            List<String> allowedModels) {

        static AgentResolveDto from(Agent a) {
            return new AgentResolveDto(
                    a.getId().toString(),
                    a.getTechnicalId(),
                    a.getEnvironment(),
                    a.getStatus(),
                    a.getRiskLevel(),
                    a.getAllowedTools(),
                    a.getAllowedModels());
        }
    }

    // ── Endpoints ─────────────────────────────────────────────────────────────

    @GetMapping
    public List<AgentDto> listAll() {
        return list.execute().stream().map(AgentDto::from).toList();
    }

    @PostMapping
    public ResponseEntity<AgentDto> createAgent(@Valid @RequestBody CreateAgentRequest body) {
        Agent agent = create.execute(new CreateAgentUseCase.Command(
                body.technicalId(), body.name(), body.description(),
                body.businessOwner(), body.technicalOwner(),
                body.environment(), body.riskLevel(), body.aiActClassification(),
                body.logMode(),
                body.logRetentionDays() > 0 ? body.logRetentionDays() : 90,
                body.allowedTools() != null ? body.allowedTools() : List.of(),
                body.allowedModels() != null ? body.allowedModels() : List.of()));
        return ResponseEntity
                .created(URI.create("/api/agents/" + agent.getId()))
                .body(AgentDto.from(agent));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AgentDto> getAgent(@PathVariable String id) {
        return get.execute(id)
                .map(a -> ResponseEntity.ok(AgentDto.from(a)))
                .orElseThrow(() -> DomainException.notFound("agent.not-found", "Agent not found: " + id, Map.of("id", id)));
    }

    /** Called by the MCP Gateway (no JWT) — protected by Kubernetes NetworkPolicy. */
    @GetMapping("/resolve/{technicalId}")
    public ResponseEntity<AgentResolveDto> resolveByTechnicalId(@PathVariable String technicalId) {
        return getByTechnicalId.execute(technicalId)
                .map(a -> ResponseEntity.ok(AgentResolveDto.from(a)))
                .orElse(ResponseEntity.notFound().build());
    }

    /** Called by the MCP Gateway to resolve an n8n agent by its service token (no JWT — NetworkPolicy). */
    @GetMapping("/resolve-token/{serviceToken}")
    public ResponseEntity<AgentResolveDto> resolveByServiceToken(@PathVariable String serviceToken) {
        return repository.findByServiceToken(serviceToken)
                .map(a -> ResponseEntity.ok(AgentResolveDto.from(a)))
                .orElse(ResponseEntity.notFound().build());
    }

    @PatchMapping("/{id}")
    public ResponseEntity<AgentDto> updateAgent(
            @PathVariable String id,
            @Valid @RequestBody UpdateAgentRequest body) {
        Agent agent = update.execute(new UpdateAgentUseCase.Command(
                id,
                body.name(), body.description(),
                body.businessOwner(), body.technicalOwner(),
                body.environment(), body.riskLevel(), body.aiActClassification(),
                body.logMode(), body.logRetentionDays(),
                body.allowedTools() != null ? body.allowedTools() : List.of(),
                body.allowedModels() != null ? body.allowedModels() : List.of()));
        return ResponseEntity.ok(AgentDto.from(agent));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<AgentDto> approveAgent(@PathVariable String id) {
        return ResponseEntity.ok(AgentDto.from(approve.execute(id)));
    }

    @PostMapping("/{id}/promote")
    public ResponseEntity<AgentDto> promoteAgent(@PathVariable String id) {
        return ResponseEntity.ok(AgentDto.from(promote.execute(id)));
    }

    @PostMapping("/{id}/suspend")
    public ResponseEntity<AgentDto> suspendAgent(@PathVariable String id) {
        return ResponseEntity.ok(AgentDto.from(suspend.execute(id)));
    }
}
