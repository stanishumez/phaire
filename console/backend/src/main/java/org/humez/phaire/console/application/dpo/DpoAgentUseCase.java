package org.humez.phaire.console.application.dpo;

import org.humez.phaire.console.domain.agent.model.Agent;
import org.humez.phaire.console.domain.agent.repository.AgentRepository;
import org.humez.phaire.console.domain.hitl.model.HitlRequest;
import org.humez.phaire.console.domain.hitl.repository.HitlRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DpoAgentUseCase {

    private final AgentRepository agentRepository;
    private final HitlRequestRepository hitlRepository;

    public DpoAgentUseCase(AgentRepository agentRepository, HitlRequestRepository hitlRepository) {
        this.agentRepository = agentRepository;
        this.hitlRepository = hitlRepository;
    }

    public record AgentPrivacyEntry(
            String id, String name, String technicalId,
            String logMode, int logRetentionDays,
            String businessOwner, String technicalOwner,
            long hitlCount) {}

    public List<AgentPrivacyEntry> listPrivacyConfig() {
        return agentRepository.findAll().stream()
                .map(a -> new AgentPrivacyEntry(
                        a.getId().value().toString(),
                        a.getName(),
                        a.getTechnicalId(),
                        a.getLogMode().name(),
                        a.getLogRetentionDays(),
                        a.getBusinessOwner(),
                        a.getTechnicalOwner(),
                        hitlRepository.countByAgentId(a.getId().value().toString())))
                .toList();
    }

    public String exportHitlCsv(String agentId) {
        List<HitlRequest> requests = hitlRepository.findByAgentId(agentId);
        StringBuilder sb = new StringBuilder("﻿");
        sb.append("id,requestedAt,agentNamespace,agentServiceAccount,toolName,environment,riskLevel,status,decidedAt,decidedBy,rejectReason\n");
        for (HitlRequest r : requests) {
            sb.append(csv(r.getId().value())).append(",");
            sb.append(csv(r.getCreatedAt())).append(",");
            sb.append(csv(r.getAgentNamespace())).append(",");
            sb.append(csv(r.getAgentServiceAccount())).append(",");
            sb.append(csv(r.getToolName())).append(",");
            sb.append(csv(r.getEnvironment())).append(",");
            sb.append(csv(r.getRiskLevel())).append(",");
            sb.append(csv(r.getStatus().name())).append(",");
            sb.append(csv(r.getDecidedAt())).append(",");
            sb.append(csv(r.getDecidedBy())).append(",");
            sb.append(csv(r.getRejectReason())).append("\n");
        }
        return sb.toString();
    }

    @Transactional
    public int purgeHitlData(String agentId) {
        return hitlRepository.deleteByAgentId(agentId);
    }

    private String csv(Object value) {
        if (value == null) return "";
        String s = value.toString();
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}
