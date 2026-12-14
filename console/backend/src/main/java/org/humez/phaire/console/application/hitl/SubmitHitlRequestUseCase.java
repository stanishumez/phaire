package org.humez.phaire.console.application.hitl;

import org.humez.phaire.console.domain.hitl.model.HitlRequest;
import org.humez.phaire.console.domain.hitl.model.HitlRequestId;
import org.humez.phaire.console.domain.hitl.repository.HitlRequestRepository;
import org.humez.phaire.console.domain.hitl.service.HitlExpirationPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Appelé par le MCP Gateway quand un outil nécessite une approbation humaine. */
@Service
public class SubmitHitlRequestUseCase {

    private final HitlRequestRepository repository;
    private final HitlExpirationPolicy policy;

    public SubmitHitlRequestUseCase(HitlRequestRepository repository, HitlExpirationPolicy policy) {
        this.repository = repository;
        this.policy = policy;
    }

    public record Command(
            String agentNamespace,
            String agentServiceAccount,
            String toolName,
            String argumentsJson,
            String agentId,
            String environment,
            String riskLevel) {}

    @Transactional
    public HitlRequest execute(Command cmd) {
        Instant now = Instant.now();
        HitlRequest request = new HitlRequest(
                HitlRequestId.generate(),
                cmd.agentNamespace(),
                cmd.agentServiceAccount(),
                cmd.toolName(),
                cmd.argumentsJson(),
                now,
                now.plus(policy.defaultTimeout()),
                cmd.agentId(),
                cmd.environment(),
                cmd.riskLevel());
        return repository.save(request);
    }
}
