package org.humez.phaire.console.domain.auth.repository;

import java.time.Instant;
import java.util.List;

public interface PasskeyRepository {
    record PasskeyInfo(String label, Instant createdAt, Instant lastUsed) {}
    int countByUsername(String username);
    List<PasskeyInfo> findByUsername(String username);
    void deleteAllForUser(String username);
}
