package org.humez.phaire.console.domain.hitl.repository;

import org.humez.phaire.console.domain.hitl.model.HitlRequest;
import org.humez.phaire.console.domain.hitl.model.HitlRequestId;
import org.humez.phaire.console.domain.hitl.model.HitlStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface HitlRequestRepository {
    HitlRequest save(HitlRequest request);
    Optional<HitlRequest> findById(HitlRequestId id);
    List<HitlRequest> findByStatus(HitlStatus status);
    List<HitlRequest> findPendingExpiredBefore(Instant cutoff);
    List<HitlRequest> findByCreatedAtBetween(Instant from, Instant to);
    List<HitlRequest> findByAgentId(String agentId);
    long countByAgentId(String agentId);
    int deleteByAgentId(String agentId);
    int deleteByAgentIdAndCreatedAtBefore(String agentId, Instant cutoff);
}
