package org.humez.phaire.console.interfaces.rest.n8n;

import org.humez.phaire.console.domain.shared.DomainException;
import java.util.Map;

import org.humez.phaire.console.application.agent.GetAgentByTechnicalIdUseCase;
import org.humez.phaire.console.application.agent.RegisterN8nAgentUseCase;
import org.humez.phaire.console.domain.agent.model.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

/**
 * n8n service-to-service API — protected by static bearer token (N8N_API_TOKEN).
 * All endpoints under /api/n8n/** require ROLE_N8N (see SecurityConfig chain 1).
 */
@RestController
@RequestMapping("/api/n8n")
public class N8nController {

    private static final Logger log = LoggerFactory.getLogger(N8nController.class);

    private final RegisterN8nAgentUseCase registerAgent;
    private final GetAgentByTechnicalIdUseCase getAgent;

    public N8nController(RegisterN8nAgentUseCase registerAgent,
                         GetAgentByTechnicalIdUseCase getAgent) {
        this.registerAgent = registerAgent;
        this.getAgent = getAgent;
    }

    // ── DTOs ──────────────────────────────────────────────────────────────────

    record RegisterRequest(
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

    record RegisterResponse(String agentId, AgentStatus status, String serviceToken) {}

    record AgentContextDto(
            String agentId,
            String technicalId,
            AgentStatus status,
            RiskLevel riskLevel,
            AgentEnvironment environment,
            List<String> allowedTools,
            List<String> allowedModels) {}

    record GovernanceEventRequest(
            @NotBlank String eventType,
            String agentId,
            Object metadata) {}

    // ── Endpoints ─────────────────────────────────────────────────────────────

    /**
     * Register or update an n8n workflow as a governed agent.
     * Idempotent — safe to call on every workflow execution.
     * Returns the agentId and serviceToken required for Tool Call and LLM Completion.
     */
    @PostMapping("/agents")
    public ResponseEntity<RegisterResponse> registerAgent(@Valid @RequestBody RegisterRequest body) {
        RegisterN8nAgentUseCase.Result result = registerAgent.execute(new RegisterN8nAgentUseCase.Command(
                body.technicalId(), body.name(), body.description(),
                body.businessOwner(), body.technicalOwner(),
                body.environment(), body.riskLevel(), body.aiActClassification(),
                body.logMode(),
                body.logRetentionDays() > 0 ? body.logRetentionDays() : 90,
                body.allowedTools() != null ? body.allowedTools() : List.of(),
                body.allowedModels() != null ? body.allowedModels() : List.of()));

        return ResponseEntity
                .created(URI.create("/api/agents/" + result.agentId()))
                .body(new RegisterResponse(result.agentId(), result.status(), result.serviceToken()));
    }

    /** Retrieve governance context for a registered agent. */
    @GetMapping("/agents/{technicalId}")
    public ResponseEntity<AgentContextDto> getAgentContext(@PathVariable String technicalId) {
        return getAgent.execute(technicalId)
                .map(a -> ResponseEntity.ok(new AgentContextDto(
                        a.getId().toString(), a.getTechnicalId(),
                        a.getStatus(), a.getRiskLevel(), a.getEnvironment(),
                        a.getAllowedTools(), a.getAllowedModels())))
                .orElseThrow(() -> DomainException.notFound("agent.not-found",
                        "Agent not found: " + technicalId, Map.of("technicalId", technicalId)));
    }

    /**
     * Emit a governance event (business decision, document generated, etc.).
     * Events are logged for audit trail — Activity view integration in a future sprint.
     */
    @PostMapping("/events")
    public ResponseEntity<Void> emitEvent(@Valid @RequestBody GovernanceEventRequest body) {
        log.info("governance-event agentId={} type={} metadata={}",
                body.agentId(), body.eventType(), body.metadata());
        return ResponseEntity.accepted().build();
    }
}
