package org.humez.phaire.console.interfaces.rest.admin;

import org.humez.phaire.console.application.admin.KillSwitchUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.security.config.Customizer.withDefaults;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(KillSwitchController.class)
@Import(KillSwitchControllerTest.TestSecurityConfig.class)
class KillSwitchControllerTest {

    @TestConfiguration
    @EnableWebSecurity
    static class TestSecurityConfig {
        @Bean
        SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
            http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(withDefaults()));
            return http.build();
        }

        @Bean
        JwtDecoder jwtDecoder() {
            return token -> { throw new UnsupportedOperationException("use jwt() post-processor"); };
        }
    }

    @Autowired MockMvc mvc;
    @MockitoBean KillSwitchUseCase killSwitch;

    @Test
    void activate_withoutJwt_returns401() throws Exception {
        mvc.perform(post("/api/admin/kill-switch"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void activate_withJwt_returns200WithCounts() throws Exception {
        when(killSwitch.execute()).thenReturn(new KillSwitchUseCase.Result(3, 5));

        mvc.perform(post("/api/admin/kill-switch").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suspendedAgents").value(3))
                .andExpect(jsonPath("$.disabledTools").value(5));
    }

    @Test
    void activate_withJwt_emptySystem_returnsZeroCounts() throws Exception {
        when(killSwitch.execute()).thenReturn(new KillSwitchUseCase.Result(0, 0));

        mvc.perform(post("/api/admin/kill-switch").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suspendedAgents").value(0))
                .andExpect(jsonPath("$.disabledTools").value(0));
    }
}
