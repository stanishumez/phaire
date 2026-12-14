package org.humez.phaire.console.infrastructure.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;

class N8nTokenAuthFilterTest {

    @AfterEach
    void clear() { SecurityContextHolder.clearContext(); }

    private static boolean authenticated(String configured, String sent) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/n8n/agents");
        if (sent != null) req.addHeader("Authorization", "Bearer " + sent);
        new N8nTokenAuthFilter(configured).doFilter(req, new MockHttpServletResponse(), new MockFilterChain());
        return SecurityContextHolder.getContext().getAuthentication() != null;
    }

    @Test
    void matchingToken_authenticates() throws Exception {
        assertThat(authenticated("s3cret", "s3cret")).isTrue();
    }

    @Test
    void wrongOrMissingToken_isRejected() throws Exception {
        assertThat(authenticated("s3cret", "other")).isFalse();
        assertThat(authenticated("s3cret", null)).isFalse();
    }

    @Test
    void unconfiguredToken_failsClosed_evenWithEmptyBearer() throws Exception {
        assertThat(authenticated("", "")).isFalse();
    }
}
