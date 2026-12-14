package org.humez.phaire.console.infrastructure.persistence.tool;

import org.humez.phaire.console.domain.agent.model.RiskLevel;
import org.humez.phaire.console.domain.tool.model.ToolCategory;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tools")
class ToolJpaEntity {

    @Id
    UUID id;

    @Column(nullable = false, unique = true)
    String name;

    @Column(nullable = false)
    String mcpServer;

    @Column(columnDefinition = "TEXT")
    String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    ToolCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    RiskLevel riskLevel;

    @Column(nullable = false)
    boolean requiresSecret;

    @Column(nullable = false)
    boolean hitlByDefault;

    @Column(nullable = false)
    boolean enabled;

    @Column(columnDefinition = "TEXT")
    String inputSchema;

    @Column(columnDefinition = "TEXT")
    String outputSchema;

    @Column(columnDefinition = "TEXT")
    String upstreamUrl;

    String secretVaultPath;
    String secretVaultKey;
    String secretParamName;

    @Column(nullable = false)
    Instant createdAt;

    @Column(nullable = false)
    Instant updatedAt;
}
