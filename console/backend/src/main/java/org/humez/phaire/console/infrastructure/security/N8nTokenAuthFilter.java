package org.humez.phaire.console.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

/**
 * Validates a static bearer token for n8n → Phaire service-to-service calls.
 * The token is configured via phaire.n8n.api-token and stored as a k8s secret.
 */
class N8nTokenAuthFilter extends OncePerRequestFilter {

    private final String expectedToken;

    N8nTokenAuthFilter(String expectedToken) {
        this.expectedToken = expectedToken;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain)
            throws ServletException, IOException {
        String auth = request.getHeader("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            String token = auth.substring(7);
            // Token vide = intégration n8n désactivée (fail closed) ; comparaison à temps constant.
            if (!expectedToken.isBlank() && MessageDigest.isEqual(
                    token.getBytes(StandardCharsets.UTF_8), expectedToken.getBytes(StandardCharsets.UTF_8))) {
                SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(
                        "n8n-service", null,
                        List.of(new SimpleGrantedAuthority("ROLE_N8N"))
                    )
                );
            }
        }
        chain.doFilter(request, response);
    }
}
