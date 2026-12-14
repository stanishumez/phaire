package org.humez.phaire.console.application.hitl;

import org.humez.phaire.console.domain.hitl.repository.HitlRequestRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Tâche planifiée : expire les demandes HITL dépassant leur délai sans décision. */
@Service
public class ExpireStaleRequestsUseCase {

    private static final Logger log = LoggerFactory.getLogger(ExpireStaleRequestsUseCase.class);

    private final HitlRequestRepository repository;

    public ExpireStaleRequestsUseCase(HitlRequestRepository repository) {
        this.repository = repository;
    }

    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void execute() {
        var expired = repository.findPendingExpiredBefore(Instant.now());
        expired.forEach(r -> {
            r.expire();
            repository.save(r);
            log.info("HITL request {} expired (agent={}/{})", r.getId(), r.getAgentNamespace(), r.getAgentServiceAccount());
        });
    }
}
