package io.github.flaxcoder.devnotes.repositories;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import io.github.flaxcoder.devnotes.models.User;

public interface UserRepository extends JpaRepository<User, Long> {
    User findByEmail(String email);
    boolean existsByEmail(String email);
    boolean existsByUsername(String username);
    long countByRoles_Name(String name);

    /** Gli handle sono salvati in minuscolo: cercarli già normalizzati (Handles.normalize). */
    Optional<User> findByHandle(String handle);
    boolean existsByHandle(String handle);
}
