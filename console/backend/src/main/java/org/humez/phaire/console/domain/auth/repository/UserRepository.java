package org.humez.phaire.console.domain.auth.repository;

import org.humez.phaire.console.domain.auth.model.User;
import org.humez.phaire.console.domain.auth.model.UserId;

import java.util.List;
import java.util.Optional;

public interface UserRepository {
    User save(User user);
    Optional<User> findById(UserId id);
    Optional<User> findByUsername(String username);
    boolean existsByUsername(String username);
    List<User> findAll();
    void delete(UserId id);
}
