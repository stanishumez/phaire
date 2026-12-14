package org.humez.phaire.console.domain.auth.model;

import java.time.Instant;

/** Agrégat racine — utilisateur de la console (Phase 0 : un seul admin). */
public class User {

    private final UserId id;
    private final String username;
    private final String displayName;
    private final Instant createdAt;

    public User(UserId id, String username, String displayName, Instant createdAt) {
        this.id = id;
        this.username = username;
        this.displayName = displayName;
        this.createdAt = createdAt;
    }

    public static User create(String username, String displayName) {
        return new User(UserId.generate(), username, displayName, Instant.now());
    }

    public UserId getId()          { return id; }
    public String getUsername()    { return username; }
    public String getDisplayName() { return displayName; }
    public Instant getCreatedAt()  { return createdAt; }
}
