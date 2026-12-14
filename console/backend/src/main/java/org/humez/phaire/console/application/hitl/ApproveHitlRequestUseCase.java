package org.humez.phaire.console.application.hitl;

import org.humez.phaire.console.domain.shared.DomainException;
import java.util.Map;

import org.humez.phaire.console.domain.hitl.model.HitlRequest;
import org.humez.phaire.console.domain.hitl.model.HitlRequestId;
import org.humez.phaire.console.domain.hitl.repository.HitlRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApproveHitlRequestUseCase {

    private final HitlRequestRepository repository;

    public ApproveHitlRequestUseCase(HitlRequestRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public HitlRequest execute(String requestId, String approvedBy) {
        HitlRequest request = repository.findById(HitlRequestId.of(requestId))
                .orElseThrow(() -> DomainException.notFound("hitl.not-found", "HITL request not found: " + requestId, Map.of("id", requestId)));
        request.approve(approvedBy);
        return repository.save(request);
    }
}
