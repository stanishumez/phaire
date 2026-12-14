package org.humez.phaire.console.infrastructure.security;

import org.humez.phaire.console.domain.auth.model.User;
import org.humez.phaire.console.domain.auth.service.TokenPolicy;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class JwtService {

    private final JwtEncoder encoder;
    private final TokenPolicy policy;

    public JwtService(JwtEncoder encoder, TokenPolicy policy) {
        this.encoder = encoder;
        this.policy = policy;
    }

    public String issue(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("phaire-console")
                .subject(user.getId().toString())
                .claim("username", user.getUsername())
                .issuedAt(now)
                .expiresAt(now.plus(policy.accessTokenTtl()))
                .build();
        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(() -> "RS256").build(), claims))
                .getTokenValue();
    }
}
