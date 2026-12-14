package org.humez.phaire.console.application.audit;

import org.humez.phaire.console.domain.agent.model.Agent;
import org.humez.phaire.console.domain.agent.repository.AgentRepository;
import org.humez.phaire.console.domain.hitl.model.HitlRequest;
import org.humez.phaire.console.domain.hitl.repository.HitlRequestRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

@Service
public class ExportAuditUseCase {

    private final HitlRequestRepository hitlRepository;
    private final AgentRepository agentRepository;

    public ExportAuditUseCase(HitlRequestRepository hitlRepository, AgentRepository agentRepository) {
        this.hitlRepository = hitlRepository;
        this.agentRepository = agentRepository;
    }

    public String exportHitlCsv(LocalDate from, LocalDate to) {
        Instant fromInstant = from.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant toInstant = to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        List<HitlRequest> requests = hitlRepository.findByCreatedAtBetween(fromInstant, toInstant);

        StringBuilder sb = new StringBuilder("﻿");
        sb.append("id,requestedAt,agentId,agentNamespace,agentServiceAccount,toolName,environment,riskLevel,status,decidedAt,decidedBy,rejectReason\n");
        for (HitlRequest r : requests) {
            sb.append(csv(r.getId().value())).append(",");
            sb.append(csv(r.getCreatedAt())).append(",");
            sb.append(csv(r.getAgentId())).append(",");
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

    public String exportAgentsCsv(LocalDate from, LocalDate to) {
        Instant fromInstant = from.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant toInstant = to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        List<Agent> agents = agentRepository.findAll().stream()
                .filter(a -> !a.getUpdatedAt().isBefore(fromInstant) && a.getUpdatedAt().isBefore(toInstant))
                .toList();

        StringBuilder sb = new StringBuilder("﻿");
        sb.append("id,technicalId,name,status,environment,riskLevel,aiActClassification,createdAt,updatedAt,businessOwner,technicalOwner,allowedTools,allowedModels,logMode,logRetentionDays\n");
        for (Agent a : agents) {
            sb.append(csv(a.getId().value())).append(",");
            sb.append(csv(a.getTechnicalId())).append(",");
            sb.append(csv(a.getName())).append(",");
            sb.append(csv(a.getStatus().name())).append(",");
            sb.append(csv(a.getEnvironment().name())).append(",");
            sb.append(csv(a.getRiskLevel().name())).append(",");
            sb.append(csv(a.getAiActClassification().name())).append(",");
            sb.append(csv(a.getCreatedAt())).append(",");
            sb.append(csv(a.getUpdatedAt())).append(",");
            sb.append(csv(a.getBusinessOwner())).append(",");
            sb.append(csv(a.getTechnicalOwner())).append(",");
            sb.append(csv(String.join(";", a.getAllowedTools()))).append(",");
            sb.append(csv(String.join(";", a.getAllowedModels()))).append(",");
            sb.append(csv(a.getLogMode().name())).append(",");
            sb.append(a.getLogRetentionDays()).append("\n");
        }
        return sb.toString();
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
