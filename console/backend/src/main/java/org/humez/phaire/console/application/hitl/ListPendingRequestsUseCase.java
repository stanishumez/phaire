package org.humez.phaire.console.application.hitl;

import org.humez.phaire.console.domain.hitl.model.HitlRequest;
import org.humez.phaire.console.domain.hitl.model.HitlStatus;
import org.humez.phaire.console.domain.hitl.repository.HitlRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ListPendingRequestsUseCase {

    private final HitlRequestRepository repository;

    public ListPendingRequestsUseCase(HitlRequestRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<HitlRequest> execute() {
        return repository.findByStatus(HitlStatus.PENDING);
    }
}
