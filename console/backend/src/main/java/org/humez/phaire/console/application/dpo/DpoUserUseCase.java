package org.humez.phaire.console.application.dpo;

import org.humez.phaire.console.domain.shared.DomainException;
import java.util.Map;

import org.humez.phaire.console.domain.auth.model.User;
import org.humez.phaire.console.domain.auth.model.UserId;
import org.humez.phaire.console.domain.auth.repository.PasskeyRepository;
import org.humez.phaire.console.domain.auth.repository.RefreshTokenRepository;
import org.humez.phaire.console.domain.auth.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class DpoUserUseCase {

    private final UserRepository userRepository;
    private final PasskeyRepository passkeyRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    public DpoUserUseCase(UserRepository userRepository,
                          PasskeyRepository passkeyRepository,
                          RefreshTokenRepository refreshTokenRepository) {
        this.userRepository = userRepository;
        this.passkeyRepository = passkeyRepository;
        this.refreshTokenRepository = refreshTokenRepository;
    }

    public record UserPrivacyEntry(String id, String username, String displayName,
                                   Instant createdAt, int passkeyCount) {}

    public record PasskeyDetail(String label, Instant createdAt, Instant lastUsed) {}

    public record UserExport(
            String id, String username, String displayName, Instant createdAt,
            List<PasskeyDetail> passkeys, Instant exportedAt) {}

    public record PurgeResult(int deletedPasskeys, boolean revokedSessions, boolean anonymized) {}

    public List<UserPrivacyEntry> listUsers() {
        return userRepository.findAll().stream()
                .map(u -> new UserPrivacyEntry(
                        u.getId().value().toString(),
                        u.getUsername(),
                        u.getDisplayName(),
                        u.getCreatedAt(),
                        passkeyRepository.countByUsername(u.getUsername())))
                .toList();
    }

    public UserExport exportUserData(String userId) {
        User user = userRepository.findById(new UserId(UUID.fromString(userId)))
                .orElseThrow(() -> DomainException.notFound("user.not-found", "User not found: " + userId, Map.of("id", userId)));

        List<PasskeyDetail> passkeys = passkeyRepository.findByUsername(user.getUsername()).stream()
                .map(p -> new PasskeyDetail(p.label(), p.createdAt(), p.lastUsed()))
                .toList();

        return new UserExport(
                user.getId().value().toString(),
                user.getUsername(),
                user.getDisplayName(),
                user.getCreatedAt(),
                passkeys,
                Instant.now());
    }

    @Transactional
    public PurgeResult purgeUserData(String userId) {
        UserId id = new UserId(UUID.fromString(userId));
        User user = userRepository.findById(id)
                .orElseThrow(() -> DomainException.notFound("user.not-found", "User not found: " + userId, Map.of("id", userId)));

        int deletedPasskeys = passkeyRepository.countByUsername(user.getUsername());
        passkeyRepository.deleteAllForUser(user.getUsername());
        refreshTokenRepository.revokeAllForUser(id);

        // Anonymize account — preserve UUID for audit trail but remove PII
        User anonymized = new User(id, "deleted-" + id.value(), "[deleted]", user.getCreatedAt());
        userRepository.save(anonymized);

        return new PurgeResult(deletedPasskeys, true, true);
    }
}
