package org.humez.phaire.console.interfaces.rest.health;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final RestClient http = RestClient.create();

    @Value("${phaire.openbao.url:http://openbao.platform.svc.cluster.local:8200}")
    private String openBaoUrl;
    @Value("${phaire.litellm.url:http://litellm.platform.svc.cluster.local:4000}")
    private String litellmUrl;
    @Value("${phaire.opa.url:http://opa.platform.svc.cluster.local:8181}")
    private String opaUrl;
    @Value("${phaire.langfuse.url:http://langfuse.platform.svc.cluster.local:3000}")
    private String langfuseUrl;
    @Value("${phaire.mcp-gateway.url:http://mcp-gateway.platform.svc.cluster.local:3100}")
    private String mcpGatewayUrl;

    @GetMapping
    public Map<String, String> health() {
        Map<String, String> result = new LinkedHashMap<>();
        result.put("openbao",     probe(openBaoUrl + "/v1/sys/health"));
        result.put("litellm",     probe(litellmUrl + "/health"));
        result.put("opa",         probe(opaUrl + "/health"));
        result.put("langfuse",    probe(langfuseUrl + "/api/public/health"));
        result.put("mcp-gateway", probe(mcpGatewayUrl + "/health"));
        return result;
    }

    private String probe(String url) {
        try {
            http.get().uri(url).retrieve().toBodilessEntity();
            return "up";
        } catch (Exception e) {
            return "down";
        }
    }
}
