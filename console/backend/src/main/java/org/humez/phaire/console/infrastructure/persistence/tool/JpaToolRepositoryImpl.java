package org.humez.phaire.console.infrastructure.persistence.tool;

import org.humez.phaire.console.domain.tool.model.Tool;
import org.humez.phaire.console.domain.tool.model.ToolId;
import org.humez.phaire.console.domain.tool.repository.ToolRepository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface SpringDataToolRepository extends JpaRepository<ToolJpaEntity, UUID> {
    boolean existsByName(String name);
}

@Repository
class JpaToolRepositoryImpl implements ToolRepository {

    private final SpringDataToolRepository spring;

    JpaToolRepositoryImpl(SpringDataToolRepository spring) {
        this.spring = spring;
    }

    @Override
    public Tool save(Tool t) {
        spring.save(toEntity(t));
        return t;
    }

    @Override
    public Optional<Tool> findById(ToolId id) {
        return spring.findById(id.value()).map(this::toDomain);
    }

    @Override
    public boolean existsByName(String name) {
        return spring.existsByName(name);
    }

    @Override
    public List<Tool> findAll() {
        return spring.findAll().stream().map(this::toDomain).toList();
    }

    private ToolJpaEntity toEntity(Tool t) {
        ToolJpaEntity e = new ToolJpaEntity();
        e.id = t.getId().value();
        e.name = t.getName();
        e.mcpServer = t.getMcpServer();
        e.description = t.getDescription();
        e.category = t.getCategory();
        e.riskLevel = t.getRiskLevel();
        e.requiresSecret = t.isRequiresSecret();
        e.hitlByDefault = t.isHitlByDefault();
        e.enabled = t.isEnabled();
        e.inputSchema = t.getInputSchema();
        e.outputSchema = t.getOutputSchema();
        e.upstreamUrl = t.getRouting().upstreamUrl();
        e.secretVaultPath = t.getRouting().secretVaultPath();
        e.secretVaultKey = t.getRouting().secretVaultKey();
        e.secretParamName = t.getRouting().secretParamName();
        e.createdAt = t.getCreatedAt();
        e.updatedAt = t.getUpdatedAt();
        return e;
    }

    private Tool toDomain(ToolJpaEntity e) {
        Tool t = new Tool(
                new ToolId(e.id),
                e.name, e.mcpServer, e.description,
                e.category, e.riskLevel,
                e.requiresSecret, e.hitlByDefault,
                e.inputSchema, e.outputSchema,
                e.createdAt);
        t.restoreEnabled(e.enabled);
        t.restoreUpdatedAt(e.updatedAt);
        t.restoreRouting(new Tool.GatewayRouting(
                e.upstreamUrl, e.secretVaultPath, e.secretVaultKey, e.secretParamName));
        return t;
    }
}
