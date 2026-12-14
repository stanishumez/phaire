package org.humez.phaire.console.application.hitl;

import org.humez.phaire.console.domain.shared.DomainException;
import java.util.Map;

import org.humez.phaire.console.domain.hitl.model.HitlRequest;
import org.humez.phaire.console.domain.hitl.model.HitlRequestId;
import org.humez.phaire.console.domain.hitl.repository.HitlRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RejectHitlRequestUseCase {

    private final HitlRequestRepository repository;

    public RejectHitlRequestUseCase(HitlRequestRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public HitlRequest execute(String requestId, String rejectedBy, String reason) {
        HitlRequest request = repository.findById(HitlRequestId.of(requestId))
                .orElseThrow(() -> DomainException.notFound("hitl.not-found", "HITL request not found: " + requestId, Map.of("id", requestId)));
        request.reject(rejectedBy, reason);
        return repository.save(request);
    }
}
