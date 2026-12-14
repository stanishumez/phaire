package org.humez.phaire.console.application.hitl;

import org.humez.phaire.console.domain.hitl.model.HitlRequest;
import org.humez.phaire.console.domain.hitl.model.HitlRequestId;
import org.humez.phaire.console.domain.hitl.repository.HitlRequestRepository;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
public class FindHitlRequestByIdUseCase {

    private final HitlRequestRepository repository;

    public FindHitlRequestByIdUseCase(HitlRequestRepository repository) {
        this.repository = repository;
    }

    public Optional<HitlRequest> execute(String id) {
        return repository.findById(new HitlRequestId(UUID.fromString(id)));
    }
}
