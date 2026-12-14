package org.humez.phaire.console.infrastructure.security;

import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * Endpoints internes MCP Gateway → console, sans JWT (ADR-006, ADR-012).
 * Ils ne doivent jamais être atteints via le proxy public : le nginx de la console
 * les bloque, et toute requête portant l'en-tête X-Real-IP (posé par ce nginx)
 * est refusée ici en défense en profondeur.
 */
final class InternalEndpoints {

    private InternalEndpoints() {}

    private static final PathPatternRequestMatcher.Builder PATHS = PathPatternRequestMatcher.withDefaults();

    static final RequestMatcher ALL = new OrRequestMatcher(
            PATHS.matcher(HttpMethod.POST, "/api/hitl/requests"),
            PATHS.matcher(HttpMethod.GET, "/api/hitl/requests/*"),
            PATHS.matcher(HttpMethod.GET, "/api/agents/resolve/*"),
            PATHS.matcher(HttpMethod.GET, "/api/agents/resolve-token/*"),
            PATHS.matcher(HttpMethod.GET, "/api/gateway/tool-registry"));

    /** En-tête posé par le nginx public (console/frontend/nginx.conf) sur toute requête /api/. */
    static final String PROXY_HEADER = "X-Real-IP";

    static final RequestMatcher VIA_PUBLIC_PROXY =
            req -> req.getHeader(PROXY_HEADER) != null && ALL.matches(req);
}
