package org.humez.phaire.console.interfaces.rest.policy;

import org.humez.phaire.console.domain.shared.DomainException;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/policies")
public class PolicyController {

    private static final Logger log = LoggerFactory.getLogger(PolicyController.class);

    private final PolicyJpaRepository repo;
    private final RestClient restClient;
    private final String opaUrl;

    public PolicyController(PolicyJpaRepository repo,
                            @Value("${phaire.opa.url}") String opaUrl) {
        this.repo = repo;
        this.opaUrl = opaUrl;
        this.restClient = RestClient.create();
    }

    // ── DTOs ─────────────────────────────────────────────────────────────────

    record PolicySummary(String id, String label, Instant updatedAt, String updatedBy) {}

    record PolicyDetail(String id, String label, String content, Instant updatedAt, String updatedBy) {}

    record SaveRequest(String content) {}

    // ── Endpoints ─────────────────────────────────────────────────────────────

    @GetMapping
    public List<PolicySummary> list() {
        return repo.findAll().stream()
                .map(e -> new PolicySummary(e.id, e.label, e.updatedAt, e.updatedBy))
                .toList();
    }

    @GetMapping("/{id}")
    public ResponseEntity<PolicyDetail> get(@PathVariable String id) {
        return repo.findById(id)
                .map(e -> ResponseEntity.ok(new PolicyDetail(e.id, e.label, e.content, e.updatedAt, e.updatedBy)))
                .orElseThrow(() -> policyNotFound(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<PolicyDetail> save(@PathVariable String id,
                                             @RequestBody SaveRequest body,
                                             @AuthenticationPrincipal Jwt jwt) {
        PolicyEntity entity = repo.findById(id).orElseThrow(() -> policyNotFound(id));

        String operator = jwt != null ? jwt.getClaimAsString("username") : "unknown";
        entity.content = body.content();
        entity.updatedAt = Instant.now();
        entity.updatedBy = operator;
        repo.save(entity);

        pushToOpa(id, body.content());

        return ResponseEntity.ok(new PolicyDetail(entity.id, entity.label, entity.content, entity.updatedAt, entity.updatedBy));
    }

    private static DomainException policyNotFound(String id) {
        return DomainException.notFound("policy.not-found", "Policy not found: " + id, Map.of("id", id));
    }

    private void pushToOpa(String policyId, String content) {
        try {
            restClient.put()
                    .uri(opaUrl + "/v1/policies/" + policyId)
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(content)
                    .retrieve()
                    .toBodilessEntity();
            log.info("policy {} pushed to OPA", policyId);
        } catch (Exception e) {
            log.warn("Failed to push policy {} to OPA: {}", policyId, e.getMessage());
        }
    }
}
