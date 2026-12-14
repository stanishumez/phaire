package org.humez.phaire.console.infrastructure.security;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.humez.phaire.console.domain.auth.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.security.web.webauthn.management.JdbcPublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.management.JdbcUserCredentialRepository;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Arrays;
import java.util.List;

import static org.springframework.security.config.Customizer.withDefaults;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${phaire.console.rp-id:localhost}")
    private String rpId;

    @Value("${phaire.console.rp-name:Phaire Console}")
    private String rpName;

    @Value("${phaire.console.allowed-origins:http://localhost:5173}")
    private String allowedOrigins;

    // Pas de valeur par défaut : sans mot de passe configuré, la connexion /admin/setup est refusée.
    @Value("${phaire.console.admin-bootstrap-password:}")
    private String adminBootstrapPassword;

    // Pas de valeur par défaut : sans token configuré, /api/n8n/** refuse tout appel.
    @Value("${phaire.n8n.api-token:}")
    private String n8nApiToken;

    // ── UserDetailsService ────────────────────────────────────────────────────

    @Bean
    UserDetailsService userDetailsService(UserRepository userRepository) {
        return username -> userRepository.findByUsername(username)
            .filter(u -> !adminBootstrapPassword.isBlank())
            .map(u -> User.withUsername(u.getUsername())
                .password(adminBootstrapPassword)
                .roles("ADMIN")
                .build())
            .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
    }

    // ── WebAuthn JDBC repositories ────────────────────────────────────────────

    @Bean
    JdbcPublicKeyCredentialUserEntityRepository webAuthnUserEntityRepository(JdbcOperations jdbc) {
        return new JdbcPublicKeyCredentialUserEntityRepository(jdbc);
    }

    @Bean
    JdbcUserCredentialRepository webAuthnCredentialRepository(JdbcOperations jdbc) {
        return new JdbcUserCredentialRepository(jdbc);
    }

    // ── JWT RS256 key pair (généré en mémoire — Phase 0) ─────────────────────

    @Bean
    KeyPair jwtKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    @Bean
    NimbusJwtEncoder jwtEncoder(KeyPair keyPair) {
        RSAKey jwk = new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
                .privateKey((RSAPrivateKey) keyPair.getPrivate())
                .build();
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwk)));
    }

    @Bean
    JwtDecoder jwtDecoder(KeyPair keyPair) {
        return NimbusJwtDecoder.withPublicKey((RSAPublicKey) keyPair.getPublic())
                .signatureAlgorithm(org.springframework.security.oauth2.jose.jws.SignatureAlgorithm.RS256)
                .build();
    }

    // ── Chain 1 : n8n service-to-service — static bearer token ─────────────────

    @Bean
    @Order(1)
    SecurityFilterChain n8nFilterChain(HttpSecurity http) throws Exception {
        http
            .securityMatcher("/api/n8n/**")
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .addFilterBefore(new N8nTokenAuthFilter(n8nApiToken), UsernamePasswordAuthenticationFilter.class)
            .authorizeHttpRequests(auth -> auth.anyRequest().hasRole("N8N"));
        return http.build();
    }

    // ── Chain 2 : form login only — no JWT resource server so the Bearer entry
    //             point never intercepts /login or /logout.

    @Bean
    @Order(2)
    SecurityFilterChain sessionFilterChain(HttpSecurity http) throws Exception {
        http
            .securityMatcher("/admin/setup", "/logout")
            .cors(cors -> cors.configurationSource(corsSource()))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
            .formLogin(form -> form
                .loginPage("/admin/setup")
                .loginProcessingUrl("/admin/setup")
                .defaultSuccessUrl("/webauthn/register", true));
        return http.build();
    }

    // ── Chain 3 : WebAuthn + JWT resource server for all other endpoints ──────
    // IF_REQUIRED so the session created by Chain 1 form login is readable here
    // (needed for /webauthn/register to know who just authenticated).
    // Dual entry point: API paths → 401 Bearer, everything else → redirect /login.
    // CSRF is re-enabled (cookie-based) so DefaultWebAuthnRegistrationPageGeneratingFilter
    // can embed the token in the page; API paths are excluded because they use Bearer JWT.

    @Bean
    @Order(3)
    SecurityFilterChain apiFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsSource()))
            .csrf(csrf -> csrf
                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                .ignoringRequestMatchers(req -> req.getServletPath().startsWith("/api/"))
            )
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**", "/actuator/health", "/webauthn/**").permitAll()
                // MCP Gateway endpoints — no JWT, cluster-internal only (ADR-006, ADR-012).
                // Arrivés via le nginx public → refusés, même si nginx laissait passer.
                .requestMatchers(InternalEndpoints.VIA_PUBLIC_PROXY).denyAll()
                .requestMatchers(InternalEndpoints.ALL).permitAll()
                .anyRequest().authenticated()
            )
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(withDefaults()))
            .webAuthn(webAuthn -> webAuthn
                .rpName(rpName)
                .rpId(rpId)
                .allowedOrigins(allowedOrigins.split(","))
            )
            .exceptionHandling(ex -> ex
                .defaultAuthenticationEntryPointFor(
                    new BearerTokenAuthenticationEntryPoint(),
                    request -> request.getServletPath().startsWith("/api/")
                )
                .defaultAuthenticationEntryPointFor(
                    new LoginUrlAuthenticationEntryPoint("/login"),
                    AnyRequestMatcher.INSTANCE
                )
            );
        return http.build();
    }

    @Bean
    CorsConfigurationSource corsSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(Arrays.asList(allowedOrigins.split(",")));
        config.setAllowedMethods(List.of("GET", "POST", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
