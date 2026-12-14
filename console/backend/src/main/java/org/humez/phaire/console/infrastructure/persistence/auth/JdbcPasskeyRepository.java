package org.humez.phaire.console.infrastructure.persistence.auth;

import org.humez.phaire.console.domain.auth.repository.PasskeyRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.List;

@Repository
class JdbcPasskeyRepository implements PasskeyRepository {

    private static final String JOIN =
            "JOIN user_entities ue ON uc.user_entity_user_id = ue.id WHERE ue.name = ?";

    private final JdbcTemplate jdbc;

    JdbcPasskeyRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public int countByUsername(String username) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_credentials uc " + JOIN, Integer.class, username);
        return count != null ? count : 0;
    }

    @Override
    public List<PasskeyInfo> findByUsername(String username) {
        return jdbc.query(
                "SELECT uc.label, uc.created, uc.last_used FROM user_credentials uc " + JOIN,
                (rs, rowNum) -> {
                    Timestamp created = rs.getTimestamp("created");
                    Timestamp lastUsed = rs.getTimestamp("last_used");
                    return new PasskeyInfo(
                            rs.getString("label"),
                            created != null ? created.toInstant() : null,
                            lastUsed != null ? lastUsed.toInstant() : null);
                },
                username);
    }

    @Override
    @Transactional
    public void deleteAllForUser(String username) {
        jdbc.update(
                "DELETE FROM user_credentials WHERE user_entity_user_id = (SELECT id FROM user_entities WHERE name = ?)",
                username);
        jdbc.update("DELETE FROM user_entities WHERE name = ?", username);
    }
}
