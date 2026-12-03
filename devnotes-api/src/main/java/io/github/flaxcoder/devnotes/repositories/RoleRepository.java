package io.github.flaxcoder.devnotes.repositories;

import org.springframework.data.jpa.repository.JpaRepository;

import io.github.flaxcoder.devnotes.models.Role;

public interface RoleRepository extends JpaRepository<Role, Long> {
    Role findByName(String name);
}
