package org.humez.phaire.console.application.tool;

import org.humez.phaire.console.domain.tool.model.Tool;
import org.humez.phaire.console.domain.tool.repository.ToolRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ListToolsUseCase {

    private final ToolRepository repository;

    public ListToolsUseCase(ToolRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<Tool> execute() {
        return repository.findAll();
    }
}
