package org.humez.phaire.console.application.hitl;

import org.humez.phaire.console.domain.agent.repository.AgentRepository;
import org.humez.phaire.console.domain.hitl.repository.HitlRequestRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Purge quotidienne des décisions HITL dépassant la politique de rétention de chaque agent.
 * Les entrées sans agentId (legacy, avant V8) ne sont pas traitées.
 */
@Service
public class HitlRetentionJob {

    private static final Logger log = LoggerFactory.getLogger(HitlRetentionJob.class);

    private final AgentRepository agentRepository;
    private final HitlRequestRepository hitlRepository;

    public HitlRetentionJob(AgentRepository agentRepository, HitlRequestRepository hitlRepository) {
        this.agentRepository = agentRepository;
        this.hitlRepository = hitlRepository;
    }

    @Scheduled(cron = "${phaire.retention.cron:0 0 2 * * *}")
    @Transactional
    public void execute() {
        Instant now = Instant.now();
        int totalDeleted = 0;

        for (var agent : agentRepository.findAll()) {
            String agentId = agent.getId().value().toString();
            Instant cutoff = now.minus(agent.getLogRetentionDays(), ChronoUnit.DAYS);
            int deleted = hitlRepository.deleteByAgentIdAndCreatedAtBefore(agentId, cutoff);
            if (deleted > 0) {
                log.info("retention: deleted {} HITL request(s) for agent {} (retentionDays={})",
                        deleted, agent.getName(), agent.getLogRetentionDays());
                totalDeleted += deleted;
            }
        }

        if (totalDeleted > 0) {
            log.info("retention: total {} HITL request(s) purged", totalDeleted);
        } else {
            log.debug("retention: nothing to purge");
        }
    }
}
