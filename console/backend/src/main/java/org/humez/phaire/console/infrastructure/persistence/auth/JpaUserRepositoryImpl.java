package org.humez.phaire.console.infrastructure.persistence.auth;

import org.humez.phaire.console.domain.auth.model.User;
import org.humez.phaire.console.domain.auth.model.UserId;
import org.humez.phaire.console.domain.auth.repository.UserRepository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface SpringDataUserRepository extends JpaRepository<UserJpaEntity, UUID> {
    Optional<UserJpaEntity> findByUsername(String username);
    boolean existsByUsername(String username);
}

@Repository
class JpaUserRepositoryImpl implements UserRepository {

    private final SpringDataUserRepository spring;

    JpaUserRepositoryImpl(SpringDataUserRepository spring) {
        this.spring = spring;
    }

    @Override
    public User save(User user) {
        UserJpaEntity e = toEntity(user);
        spring.save(e);
        return user;
    }

    @Override
    public Optional<User> findById(UserId id) {
        return spring.findById(id.value()).map(this::toDomain);
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return spring.findByUsername(username).map(this::toDomain);
    }

    @Override
    public boolean existsByUsername(String username) {
        return spring.existsByUsername(username);
    }

    @Override
    public List<User> findAll() {
        return spring.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public void delete(UserId id) {
        spring.deleteById(id.value());
    }

    private UserJpaEntity toEntity(User u) {
        UserJpaEntity e = new UserJpaEntity();
        e.id = u.getId().value();
        e.username = u.getUsername();
        e.displayName = u.getDisplayName();
        e.createdAt = u.getCreatedAt();
        return e;
    }

    private User toDomain(UserJpaEntity e) {
        return new User(new UserId(e.id), e.username, e.displayName, e.createdAt);
    }
}
