package org.humez.phaire.console.application.dpo;

import org.humez.phaire.console.domain.shared.DomainException;

import org.humez.phaire.console.domain.auth.model.User;
import org.humez.phaire.console.domain.auth.model.UserId;
import org.humez.phaire.console.domain.auth.repository.PasskeyRepository;
import org.humez.phaire.console.domain.auth.repository.RefreshTokenRepository;
import org.humez.phaire.console.domain.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DpoUserUseCaseTest {

    @Mock UserRepository userRepository;
    @Mock PasskeyRepository passkeyRepository;
    @Mock RefreshTokenRepository refreshTokenRepository;

    DpoUserUseCase useCase;

    private static final String USER_UUID = "00000000-0000-0000-0000-000000000001";
    private static final UserId USER_ID = new UserId(UUID.fromString(USER_UUID));

    @BeforeEach
    void setUp() {
        useCase = new DpoUserUseCase(userRepository, passkeyRepository, refreshTokenRepository);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private User user() {
        return new User(USER_ID, "admin", "Admin Phaire", Instant.parse("2026-01-01T00:00:00Z"));
    }

    private PasskeyRepository.PasskeyInfo passkey(String label) {
        return new PasskeyRepository.PasskeyInfo(label,
                Instant.parse("2026-01-15T10:00:00Z"),
                Instant.parse("2026-06-01T08:00:00Z"));
    }

    // ── listUsers ─────────────────────────────────────────────────────────────

    @Test
    void listUsers_returnsEntriesWithPasskeyCount() {
        when(userRepository.findAll()).thenReturn(List.of(user()));
        when(passkeyRepository.countByUsername("admin")).thenReturn(2);

        List<DpoUserUseCase.UserPrivacyEntry> entries = useCase.listUsers();

        assertThat(entries).hasSize(1);
        DpoUserUseCase.UserPrivacyEntry e = entries.get(0);
        assertThat(e.id()).isEqualTo(USER_UUID);
        assertThat(e.username()).isEqualTo("admin");
        assertThat(e.passkeyCount()).isEqualTo(2);
    }

    @Test
    void listUsers_emptyRepository_returnsEmptyList() {
        when(userRepository.findAll()).thenReturn(List.of());

        assertThat(useCase.listUsers()).isEmpty();
        verify(passkeyRepository, never()).countByUsername(any());
    }

    // ── exportUserData ────────────────────────────────────────────────────────

    @Test
    void exportUserData_includesProfileAndPasskeys() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user()));
        when(passkeyRepository.findByUsername("admin")).thenReturn(List.of(
                passkey("Touch ID"), passkey("Face ID")));

        DpoUserUseCase.UserExport export = useCase.exportUserData(USER_UUID);

        assertThat(export.username()).isEqualTo("admin");
        assertThat(export.displayName()).isEqualTo("Admin Phaire");
        assertThat(export.passkeys()).hasSize(2);
        assertThat(export.passkeys().get(0).label()).isEqualTo("Touch ID");
        assertThat(export.exportedAt()).isNotNull();
    }

    @Test
    void exportUserData_unknownUser_throwsNotFound() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.exportUserData(USER_UUID))
                .isInstanceOf(DomainException.class)
                .hasFieldOrPropertyWithValue("code", "user.not-found")
                .hasMessageContaining(USER_UUID);
    }

    // ── purgeUserData ─────────────────────────────────────────────────────────

    @Test
    void purgeUserData_deletesPasskeysRevokesSessionsAndAnonymizes() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user()));
        when(passkeyRepository.countByUsername("admin")).thenReturn(1);
        when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        DpoUserUseCase.PurgeResult result = useCase.purgeUserData(USER_UUID);

        assertThat(result.deletedPasskeys()).isEqualTo(1);
        assertThat(result.revokedSessions()).isTrue();
        assertThat(result.anonymized()).isTrue();
        verify(passkeyRepository).deleteAllForUser("admin");
        verify(refreshTokenRepository).revokeAllForUser(USER_ID);
    }

    @Test
    void purgeUserData_anonymizesUsernameAndDisplayName() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user()));
        when(passkeyRepository.countByUsername("admin")).thenReturn(0);
        when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        useCase.purgeUserData(USER_UUID);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertThat(saved.getUsername()).startsWith("deleted-");
        assertThat(saved.getDisplayName()).isEqualTo("[deleted]");
        assertThat(saved.getId()).isEqualTo(USER_ID);
    }

    @Test
    void purgeUserData_unknownUser_throwsNotFound() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.purgeUserData(USER_UUID))
                .isInstanceOf(DomainException.class)
                .hasFieldOrPropertyWithValue("code", "user.not-found")
                .hasMessageContaining(USER_UUID);

        verify(passkeyRepository, never()).deleteAllForUser(any());
        verify(refreshTokenRepository, never()).revokeAllForUser(any());
    }
}
