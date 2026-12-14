package org.humez.phaire.console.infrastructure.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class InternalEndpointsTest {

    private static MockHttpServletRequest req(String method, String path, boolean viaNginx) {
        MockHttpServletRequest r = new MockHttpServletRequest(method, path);
        r.setServletPath(path);
        if (viaNginx) r.addHeader(InternalEndpoints.PROXY_HEADER, "203.0.113.7");
        return r;
    }

    @Test
    void internalEndpoints_fromGateway_areAllowed() {
        assertThat(InternalEndpoints.ALL.matches(req("POST", "/api/hitl/requests", false))).isTrue();
        assertThat(InternalEndpoints.ALL.matches(req("GET", "/api/hitl/requests/abc", false))).isTrue();
        assertThat(InternalEndpoints.ALL.matches(req("GET", "/api/agents/resolve/demo-agent", false))).isTrue();
        assertThat(InternalEndpoints.ALL.matches(req("GET", "/api/agents/resolve-token/x", false))).isTrue();
        assertThat(InternalEndpoints.ALL.matches(req("GET", "/api/gateway/tool-registry", false))).isTrue();
        assertThat(InternalEndpoints.VIA_PUBLIC_PROXY.matches(req("POST", "/api/hitl/requests", false))).isFalse();
    }

    @Test
    void internalEndpoints_viaPublicProxy_areDenied() {
        assertThat(InternalEndpoints.VIA_PUBLIC_PROXY.matches(req("POST", "/api/hitl/requests", true))).isTrue();
        assertThat(InternalEndpoints.VIA_PUBLIC_PROXY.matches(req("GET", "/api/agents/resolve/demo-agent", true))).isTrue();
        assertThat(InternalEndpoints.VIA_PUBLIC_PROXY.matches(req("GET", "/api/gateway/tool-registry", true))).isTrue();
    }

    @Test
    void consoleRoutes_viaPublicProxy_areNotAffected() {
        // Liste HITL et décisions opérateur : JWT, via nginx
        assertThat(InternalEndpoints.VIA_PUBLIC_PROXY.matches(req("GET", "/api/hitl/requests", true))).isFalse();
        assertThat(InternalEndpoints.VIA_PUBLIC_PROXY.matches(req("PATCH", "/api/hitl/requests/abc/approve", true))).isFalse();
        assertThat(InternalEndpoints.VIA_PUBLIC_PROXY.matches(req("GET", "/api/agents/abc", true))).isFalse();
    }
}
