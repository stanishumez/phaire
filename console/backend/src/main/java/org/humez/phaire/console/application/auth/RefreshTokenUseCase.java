package org.humez.phaire.console.application.auth;

import org.humez.phaire.console.domain.shared.DomainException;

import org.humez.phaire.console.domain.auth.model.RefreshToken;
import org.humez.phaire.console.domain.auth.model.User;
import org.humez.phaire.console.domain.auth.repository.RefreshTokenRepository;
import org.humez.phaire.console.domain.auth.repository.UserRepository;
import org.humez.phaire.console.domain.auth.service.TokenPolicy;
import org.humez.phaire.console.infrastructure.security.JwtService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class RefreshTokenUseCase {

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final TokenPolicy tokenPolicy;
    private final JwtService jwtService;

    public RefreshTokenUseCase(
            RefreshTokenRepository refreshTokenRepository,
            UserRepository userRepository,
            TokenPolicy tokenPolicy,
            JwtService jwtService) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.userRepository = userRepository;
        this.tokenPolicy = tokenPolicy;
        this.jwtService = jwtService;
    }

    public record Result(String accessToken, String refreshToken) {}

    @Transactional
    public Result execute(String incomingRefreshToken) {
        String hash = sha256(incomingRefreshToken);
        RefreshToken stored = refreshTokenRepository.findByTokenHash(hash)
                .filter(RefreshToken::isValid)
                .orElseThrow(() -> DomainException.unauthorized("auth.invalid-refresh-token", "Invalid or expired refresh token"));

        User user = userRepository.findById(stored.getUserId())
                .orElseThrow(() -> new IllegalStateException("User not found"));

        // Rotation : révoke l'ancien, émet un nouveau
        stored.revoke();
        refreshTokenRepository.save(stored);

        String newRawToken = UUID.randomUUID().toString();
        RefreshToken newToken = new RefreshToken(
                UUID.randomUUID(),
                user.getId(),
                sha256(newRawToken),
                Instant.now().plus(tokenPolicy.refreshTokenTtl()));
        refreshTokenRepository.save(newToken);

        return new Result(jwtService.issue(user), newRawToken);
    }

    public static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes());
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
