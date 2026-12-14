package org.humez.phaire.console.domain.tool.repository;

import org.humez.phaire.console.domain.tool.model.Tool;
import org.humez.phaire.console.domain.tool.model.ToolId;

import java.util.List;
import java.util.Optional;

public interface ToolRepository {
    Tool save(Tool tool);
    Optional<Tool> findById(ToolId id);
    boolean existsByName(String name);
    List<Tool> findAll();
}
