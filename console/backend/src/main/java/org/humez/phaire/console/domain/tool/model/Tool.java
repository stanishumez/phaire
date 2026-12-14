package org.humez.phaire.console.domain.tool.model;

import org.humez.phaire.console.domain.shared.DomainException;
import java.util.Map;

import org.humez.phaire.console.domain.agent.model.RiskLevel;

import java.time.Instant;

/** Agrégat racine — outil MCP enregistré dans le registre de gouvernance. */
public class Tool {

    private final ToolId id;
    private final Instant createdAt;

    private String name;
    private String mcpServer;
    private String description;
    private ToolCategory category;
    private RiskLevel riskLevel;
    private boolean requiresSecret;
    private boolean hitlByDefault;
    private boolean enabled;
    private String inputSchema;
    private String outputSchema;
    private GatewayRouting routing;
    private Instant updatedAt;

    /**
     * Routage MCP Gateway (ADR-012) : URL upstream et injection de secret OpenBao.
     * Les champs secret* désignent l'emplacement du secret, jamais sa valeur.
     */
    public record GatewayRouting(
            String upstreamUrl,
            String secretVaultPath,
            String secretVaultKey,
            String secretParamName) {

        public static final GatewayRouting NONE = new GatewayRouting(null, null, null, null);

        public boolean hasSecretInjection() {
            return notBlank(secretVaultPath) && notBlank(secretVaultKey) && notBlank(secretParamName);
        }

        public boolean isRoutable() {
            return notBlank(upstreamUrl);
        }

        private static boolean notBlank(String s) {
            return s != null && !s.isBlank();
        }
    }

    public Tool(
            ToolId id,
            String name,
            String mcpServer,
            String description,
            ToolCategory category,
            RiskLevel riskLevel,
            boolean requiresSecret,
            boolean hitlByDefault,
            String inputSchema,
            String outputSchema,
            Instant createdAt) {
        this.id = id;
        this.name = name;
        this.mcpServer = mcpServer;
        this.description = description;
        this.category = category;
        this.riskLevel = riskLevel;
        this.requiresSecret = requiresSecret;
        this.hitlByDefault = hitlByDefault;
        this.enabled = true;
        this.inputSchema = inputSchema;
        this.outputSchema = outputSchema;
        this.routing = GatewayRouting.NONE;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    public void update(
            String mcpServer,
            String description,
            ToolCategory category,
            RiskLevel riskLevel,
            boolean requiresSecret,
            boolean hitlByDefault,
            String inputSchema,
            String outputSchema) {
        this.mcpServer = mcpServer;
        this.description = description;
        this.category = category;
        this.riskLevel = riskLevel;
        this.requiresSecret = requiresSecret;
        this.hitlByDefault = hitlByDefault;
        this.inputSchema = inputSchema;
        this.outputSchema = outputSchema;
        this.updatedAt = Instant.now();
    }

    /** Un outil nécessitant un secret doit déclarer où le gateway le lit (ADR-012). */
    public void configureRouting(GatewayRouting routing) {
        GatewayRouting r = routing != null ? routing : GatewayRouting.NONE;
        if (requiresSecret && !r.hasSecretInjection()) {
            throw DomainException.ruleViolation("tool.secret-location-required",
                    "Tool '" + name + "' requires a secret: secretVaultPath, secretVaultKey and secretParamName are mandatory",
                    Map.of("name", name));
        }
        this.routing = r;
        this.updatedAt = Instant.now();
    }

    // Reconstruit depuis la persistance, sans validation (données antérieures à V11)
    public void restoreRouting(GatewayRouting routing) {
        this.routing = routing != null ? routing : GatewayRouting.NONE;
    }

    public void disable() {
        this.enabled = false;
        this.updatedAt = Instant.now();
    }

    public void enable() {
        this.enabled = true;
        this.updatedAt = Instant.now();
    }

    public void forceHitl() {
        this.hitlByDefault = true;
        this.updatedAt = Instant.now();
    }

    // Reconstruit depuis la persistance : sans cela, updatedAt retomberait sur createdAt à chaque lecture.
    public void restoreUpdatedAt(Instant updatedAt) {
        if (updatedAt != null) this.updatedAt = updatedAt;
    }

    // Reconstruit depuis la persistance
    public void restoreEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public ToolId getId()             { return id; }
    public String getName()           { return name; }
    public String getMcpServer()      { return mcpServer; }
    public String getDescription()    { return description; }
    public ToolCategory getCategory() { return category; }
    public RiskLevel getRiskLevel()   { return riskLevel; }
    public boolean isRequiresSecret() { return requiresSecret; }
    public boolean isHitlByDefault()  { return hitlByDefault; }
    public boolean isEnabled()        { return enabled; }
    public String getInputSchema()    { return inputSchema; }
    public String getOutputSchema()   { return outputSchema; }
    public GatewayRouting getRouting() { return routing; }
    public Instant getCreatedAt()     { return createdAt; }
    public Instant getUpdatedAt()     { return updatedAt; }
}
