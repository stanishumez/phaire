package org.humez.phaire.console.infrastructure.persistence.hitl;

import org.humez.phaire.console.domain.hitl.model.HitlRequest;
import org.humez.phaire.console.domain.hitl.model.HitlRequestId;
import org.humez.phaire.console.domain.hitl.model.HitlStatus;
import org.humez.phaire.console.domain.hitl.repository.HitlRequestRepository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface SpringDataHitlRepository extends JpaRepository<HitlRequestJpaEntity, UUID> {
    List<HitlRequestJpaEntity> findByStatus(HitlStatus status);

    @Query("SELECT r FROM HitlRequestJpaEntity r WHERE r.status = 'PENDING' AND r.expiresAt < :cutoff")
    List<HitlRequestJpaEntity> findPendingExpiredBefore(Instant cutoff);

    List<HitlRequestJpaEntity> findByCreatedAtBetween(Instant from, Instant to);
    List<HitlRequestJpaEntity> findByAgentId(String agentId);
    long countByAgentId(String agentId);

    @Modifying
    @Transactional
    @Query("DELETE FROM HitlRequestJpaEntity r WHERE r.agentId = :agentId")
    int deleteByAgentId(String agentId);

    @Modifying
    @Transactional
    @Query("DELETE FROM HitlRequestJpaEntity r WHERE r.agentId = :agentId AND r.createdAt < :cutoff")
    int deleteByAgentIdAndCreatedAtBefore(String agentId, Instant cutoff);
}

@Repository
class JpaHitlRequestRepositoryImpl implements HitlRequestRepository {

    private final SpringDataHitlRepository spring;

    JpaHitlRequestRepositoryImpl(SpringDataHitlRepository spring) {
        this.spring = spring;
    }

    @Override
    public HitlRequest save(HitlRequest r) {
        spring.save(toEntity(r));
        return r;
    }

    @Override
    public Optional<HitlRequest> findById(HitlRequestId id) {
        return spring.findById(id.value()).map(this::toDomain);
    }

    @Override
    public List<HitlRequest> findByStatus(HitlStatus status) {
        return spring.findByStatus(status).stream().map(this::toDomain).toList();
    }

    @Override
    public List<HitlRequest> findPendingExpiredBefore(Instant cutoff) {
        return spring.findPendingExpiredBefore(cutoff).stream().map(this::toDomain).toList();
    }

    @Override
    public List<HitlRequest> findByCreatedAtBetween(Instant from, Instant to) {
        return spring.findByCreatedAtBetween(from, to).stream().map(this::toDomain).toList();
    }

    @Override
    public List<HitlRequest> findByAgentId(String agentId) {
        return spring.findByAgentId(agentId).stream().map(this::toDomain).toList();
    }

    @Override
    public long countByAgentId(String agentId) {
        return spring.countByAgentId(agentId);
    }

    @Override
    public int deleteByAgentId(String agentId) {
        return spring.deleteByAgentId(agentId);
    }

    @Override
    public int deleteByAgentIdAndCreatedAtBefore(String agentId, Instant cutoff) {
        return spring.deleteByAgentIdAndCreatedAtBefore(agentId, cutoff);
    }

    private HitlRequestJpaEntity toEntity(HitlRequest r) {
        HitlRequestJpaEntity e = new HitlRequestJpaEntity();
        e.id = r.getId().value();
        e.agentNamespace = r.getAgentNamespace();
        e.agentServiceAccount = r.getAgentServiceAccount();
        e.toolName = r.getToolName();
        e.argumentsJson = r.getArgumentsJson();
        e.createdAt = r.getCreatedAt();
        e.expiresAt = r.getExpiresAt();
        e.status = r.getStatus();
        e.decidedAt = r.getDecidedAt();
        e.decidedBy = r.getDecidedBy();
        e.rejectReason = r.getRejectReason();
        e.agentId = r.getAgentId();
        e.environment = r.getEnvironment();
        e.riskLevel = r.getRiskLevel();
        return e;
    }

    private HitlRequest toDomain(HitlRequestJpaEntity e) {
        HitlRequest r = new HitlRequest(
                new HitlRequestId(e.id),
                e.agentNamespace, e.agentServiceAccount,
                e.toolName, e.argumentsJson,
                e.createdAt, e.expiresAt,
                e.agentId, e.environment, e.riskLevel);
        switch (e.status) {
            case APPROVED -> r.approve(e.decidedBy);
            case REJECTED -> r.reject(e.decidedBy, e.rejectReason);
            case EXPIRED  -> r.expire();
            default -> {}
        }
        return r;
    }
}
