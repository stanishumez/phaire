package org.humez.phaire.console.application.tool;

import org.humez.phaire.console.domain.shared.DomainException;
import java.util.Map;

import org.humez.phaire.console.domain.tool.model.Tool;
import org.humez.phaire.console.domain.tool.model.ToolId;
import org.humez.phaire.console.domain.tool.repository.ToolRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SetToolStateUseCase {

    private final ToolRepository repository;

    public SetToolStateUseCase(ToolRepository repository) {
        this.repository = repository;
    }

    public enum Action { ENABLE, DISABLE, FORCE_HITL }

    @Transactional
    public Tool execute(String id, Action action) {
        Tool tool = repository.findById(ToolId.of(id))
                .orElseThrow(() -> DomainException.notFound("tool.not-found", "Tool not found: " + id, Map.of("id", id)));
        switch (action) {
            case ENABLE     -> tool.enable();
            case DISABLE    -> tool.disable();
            case FORCE_HITL -> tool.forceHitl();
        }
        return repository.save(tool);
    }
}
