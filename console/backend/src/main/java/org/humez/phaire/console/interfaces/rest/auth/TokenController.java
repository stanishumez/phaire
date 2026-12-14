package org.humez.phaire.console.interfaces.rest.auth;

import org.humez.phaire.console.application.auth.RefreshTokenUseCase;
import org.humez.phaire.console.domain.auth.model.RefreshToken;
import org.humez.phaire.console.domain.auth.repository.RefreshTokenRepository;
import org.humez.phaire.console.domain.auth.repository.UserRepository;
import org.humez.phaire.console.domain.auth.service.TokenPolicy;
import org.humez.phaire.console.infrastructure.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
public class TokenController {

    private final RefreshTokenUseCase refreshTokenUseCase;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;
    private final TokenPolicy tokenPolicy;

    public TokenController(
            RefreshTokenUseCase refreshTokenUseCase,
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            JwtService jwtService,
            TokenPolicy tokenPolicy) {
        this.refreshTokenUseCase = refreshTokenUseCase;
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtService = jwtService;
        this.tokenPolicy = tokenPolicy;
    }

    record RefreshRequest(String refreshToken) {}
    record TokenResponse(String accessToken, String refreshToken) {}
    record CsrfResponse(String token) {}

    /**
     * Forces the deferred CSRF token to be generated (sets XSRF-TOKEN cookie) and returns
     * the XOR-encoded value that the SPA must send as X-XSRF-TOKEN header.
     */
    @GetMapping("/csrf")
    public ResponseEntity<CsrfResponse> csrf(CsrfToken csrfToken) {
        return ResponseEntity.ok(new CsrfResponse(csrfToken.getToken()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(@RequestBody RefreshRequest body) {
        RefreshTokenUseCase.Result result = refreshTokenUseCase.execute(body.refreshToken());
        return ResponseEntity.ok(new TokenResponse(result.accessToken(), result.refreshToken()));
    }

    /** Échange la session Spring Security (créée après /login/webauthn) contre un JWT. */
    @GetMapping("/token")
    public ResponseEntity<TokenResponse> token(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        var user = userRepository.findByUsername(authentication.getName())
                .orElseThrow();
        String rawRefresh = UUID.randomUUID().toString();
        var rt = new RefreshToken(
                UUID.randomUUID(),
                user.getId(),
                RefreshTokenUseCase.sha256(rawRefresh),
                Instant.now().plus(tokenPolicy.refreshTokenTtl()));
        refreshTokenRepository.save(rt);
        return ResponseEntity.ok(new TokenResponse(jwtService.issue(user), rawRefresh));
    }
}
