package org.humez.phaire.console.infrastructure.security;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jwt.SignedJWT;
import org.humez.phaire.console.domain.auth.model.User;
import org.humez.phaire.console.domain.auth.model.UserId;
import org.humez.phaire.console.domain.auth.service.TokenPolicy;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;

import static org.assertj.core.api.Assertions.*;

class JwtServiceTest {

    private static JwtService service;

    @BeforeAll
    static void setup() throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        KeyPair kp = gen.generateKeyPair();
        RSAKey jwk = new RSAKey.Builder((RSAPublicKey) kp.getPublic())
                .privateKey((RSAPrivateKey) kp.getPrivate())
                .build();
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwk)));
        service = new JwtService(encoder, new TokenPolicy());
    }

    private User user() {
        return new User(UserId.generate(), "alice", "Alice", Instant.now());
    }

    @Test
    void issue_returnsNonBlankToken() {
        assertThat(service.issue(user())).isNotBlank();
    }

    @Test
    void issue_subjectIsUserId() throws Exception {
        User u = user();
        SignedJWT jwt = SignedJWT.parse(service.issue(u));
        assertThat(jwt.getJWTClaimsSet().getSubject()).isEqualTo(u.getId().toString());
    }

    @Test
    void issue_usernameClaimMatchesUser() throws Exception {
        User u = user();
        SignedJWT jwt = SignedJWT.parse(service.issue(u));
        assertThat(jwt.getJWTClaimsSet().getStringClaim("username")).isEqualTo("alice");
    }

    @Test
    void issue_issuerIsConsole() throws Exception {
        SignedJWT jwt = SignedJWT.parse(service.issue(user()));
        assertThat(jwt.getJWTClaimsSet().getIssuer()).isEqualTo("phaire-console");
    }

    @Test
    void issue_expiresInOneHour() throws Exception {
        Instant before = Instant.now();
        SignedJWT jwt = SignedJWT.parse(service.issue(user()));
        Instant exp = jwt.getJWTClaimsSet().getExpirationTime().toInstant();
        // TokenPolicy.accessTokenTtl() = 1h; accept ±10s for slow machines
        assertThat(exp)
                .isAfter(before.plusSeconds(3590))
                .isBefore(before.plusSeconds(3610));
    }
}
