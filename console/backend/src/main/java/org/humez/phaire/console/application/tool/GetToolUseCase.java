package org.humez.phaire.console.application.tool;

import org.humez.phaire.console.domain.tool.model.Tool;
import org.humez.phaire.console.domain.tool.model.ToolId;
import org.humez.phaire.console.domain.tool.repository.ToolRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class GetToolUseCase {

    private final ToolRepository repository;

    public GetToolUseCase(ToolRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Optional<Tool> execute(String id) {
        return repository.findById(ToolId.of(id));
    }
}
