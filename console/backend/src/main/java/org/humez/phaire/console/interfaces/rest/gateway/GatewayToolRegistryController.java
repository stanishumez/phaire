package org.humez.phaire.console.interfaces.rest.gateway;

import org.humez.phaire.console.application.tool.ListToolsUseCase;
import org.humez.phaire.console.domain.agent.model.RiskLevel;
import org.humez.phaire.console.domain.tool.model.Tool;
import org.humez.phaire.console.domain.tool.model.ToolCategory;
import org.springframework.http.ResponseEntity;
import org.springframework.util.DigestUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;

/**
 * Registre d'outils consommé par le MCP Gateway (ADR-012).
 * Sans JWT — protégé par NetworkPolicy, comme /api/agents/resolve (ADR-006),
 * et bloqué côté nginx public. Ne contient aucun secret : seulement leur emplacement OpenBao.
 * Seuls les outils activés et routables (URL upstream renseignée) sont publiés :
 * un outil absent est refusé par le gateway.
 */
@RestController
@RequestMapping("/api/gateway")
public class GatewayToolRegistryController {

    private final ListToolsUseCase list;

    public GatewayToolRegistryController(ListToolsUseCase list) {
        this.list = list;
    }

    record SecretInjectionDto(String vaultPath, String vaultKey, String paramName) {}

    record RegistryToolDto(
            String name,
            String mcpServer,
            String upstreamUrl,
            String description,
            ToolCategory category,
            RiskLevel riskLevel,
            boolean hitlByDefault,
            String inputSchema,
            SecretInjectionDto secretInjection) {

        static RegistryToolDto from(Tool t) {
            Tool.GatewayRouting r = t.getRouting();
            SecretInjectionDto secret = r.hasSecretInjection()
                    ? new SecretInjectionDto(r.secretVaultPath(), r.secretVaultKey(), r.secretParamName())
                    : null;
            return new RegistryToolDto(
                    t.getName(), t.getMcpServer(), r.upstreamUrl(), t.getDescription(),
                    t.getCategory(), t.getRiskLevel(), t.isHitlByDefault(),
                    t.getInputSchema(), secret);
        }
    }

    record RegistryDto(String version, List<RegistryToolDto> tools) {}

    @GetMapping("/tool-registry")
    public ResponseEntity<RegistryDto> toolRegistry(WebRequest request) {
        List<RegistryToolDto> tools = list.execute().stream()
                .filter(Tool::isEnabled)
                .filter(t -> t.getRouting().isRoutable())
                // un outil nécessitant un secret mais sans emplacement OpenBao n'est pas publiable
                .filter(t -> !t.isRequiresSecret() || t.getRouting().hasSecretInjection())
                .sorted(Comparator.comparing(Tool::getName))
                .map(RegistryToolDto::from)
                .toList();

        // toString() des records : déterministe, couvre tous les champs publiés
        String version = DigestUtils.md5DigestAsHex(tools.toString().getBytes(StandardCharsets.UTF_8));
        if (request.checkNotModified(version)) {
            return null; // 304 positionné par checkNotModified
        }
        return ResponseEntity.ok().eTag(version).body(new RegistryDto(version, tools));
    }
}
