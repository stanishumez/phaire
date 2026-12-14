package org.humez.phaire.console.interfaces.rest.hitl;

import org.humez.phaire.console.domain.shared.DomainException;
import java.util.Map;

import org.humez.phaire.console.application.hitl.ApproveHitlRequestUseCase;
import org.humez.phaire.console.application.hitl.FindHitlRequestByIdUseCase;
import org.humez.phaire.console.application.hitl.ListPendingRequestsUseCase;
import org.humez.phaire.console.application.hitl.RejectHitlRequestUseCase;
import org.humez.phaire.console.application.hitl.SubmitHitlRequestUseCase;
import org.humez.phaire.console.domain.hitl.model.HitlRequest;
import org.humez.phaire.console.domain.hitl.model.HitlStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/hitl/requests")
public class HitlController {

    private final SubmitHitlRequestUseCase submit;
    private final FindHitlRequestByIdUseCase findById;
    private final ListPendingRequestsUseCase list;
    private final ApproveHitlRequestUseCase approve;
    private final RejectHitlRequestUseCase reject;

    public HitlController(
            SubmitHitlRequestUseCase submit,
            FindHitlRequestByIdUseCase findById,
            ListPendingRequestsUseCase list,
            ApproveHitlRequestUseCase approve,
            RejectHitlRequestUseCase reject) {
        this.submit = submit;
        this.findById = findById;
        this.list = list;
        this.approve = approve;
        this.reject = reject;
    }

    // ── DTOs ─────────────────────────────────────────────────────────────────

    record SubmitRequest(String agentNamespace, String agentServiceAccount,
                         String toolName, String argumentsJson,
                         String agentId, String environment, String riskLevel) {}

    record DecisionRequest(String reason) {}

    record HitlRequestDto(String id, String agentNamespace, String agentServiceAccount,
                          String toolName, String argumentsJson,
                          Instant createdAt, Instant expiresAt,
                          HitlStatus status, Instant decidedAt,
                          String decidedBy, String rejectReason,
                          String agentId, String environment, String riskLevel) {
        static HitlRequestDto from(HitlRequest r) {
            return new HitlRequestDto(
                    r.getId().toString(), r.getAgentNamespace(), r.getAgentServiceAccount(),
                    r.getToolName(), r.getArgumentsJson(),
                    r.getCreatedAt(), r.getExpiresAt(),
                    r.getStatus(), r.getDecidedAt(),
                    r.getDecidedBy(), r.getRejectReason(),
                    r.getAgentId(), r.getEnvironment(), r.getRiskLevel());
        }
    }

    // ── Endpoints ─────────────────────────────────────────────────────────────

    /** Appelé par le MCP Gateway — pas d'auth JWT requise, protégé par NetworkPolicy. */
    @PostMapping
    public ResponseEntity<HitlRequestDto> submit(@RequestBody SubmitRequest body) {
        HitlRequest r = submit.execute(new SubmitHitlRequestUseCase.Command(
                body.agentNamespace(), body.agentServiceAccount(),
                body.toolName(), body.argumentsJson(),
                body.agentId(), body.environment(), body.riskLevel()));
        return ResponseEntity.ok(HitlRequestDto.from(r));
    }

    /** Appelé par le MCP Gateway pour connaître le statut d'une demande (polling). */
    @GetMapping("/{id}")
    public ResponseEntity<HitlRequestDto> getStatus(@PathVariable String id) {
        return findById.execute(id)
                .map(r -> ResponseEntity.ok(HitlRequestDto.from(r)))
                .orElseThrow(() -> DomainException.notFound("hitl.not-found", "HITL request not found: " + id, Map.of("id", id)));
    }

    /** Liste les demandes PENDING — pour la console admin. */
    @GetMapping
    public List<HitlRequestDto> listPending() {
        return list.execute().stream().map(HitlRequestDto::from).toList();
    }

    @PatchMapping("/{id}/approve")
    public ResponseEntity<HitlRequestDto> approve(
            @PathVariable String id,
            @AuthenticationPrincipal Jwt jwt) {
        String username = jwt.getClaimAsString("username");
        return ResponseEntity.ok(HitlRequestDto.from(approve.execute(id, username)));
    }

    @PatchMapping("/{id}/reject")
    public ResponseEntity<HitlRequestDto> reject(
            @PathVariable String id,
            @RequestBody(required = false) DecisionRequest body,
            @AuthenticationPrincipal Jwt jwt) {
        String username = jwt.getClaimAsString("username");
        String reason = body != null ? body.reason() : null;
        return ResponseEntity.ok(HitlRequestDto.from(reject.execute(id, username, reason)));
    }
}
