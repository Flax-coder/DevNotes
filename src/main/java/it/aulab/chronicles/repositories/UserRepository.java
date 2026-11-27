package it.aulab.chronicles.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import it.aulab.chronicles.models.User;

public interface UserRepository extends JpaRepository<User, Long> {
    User findByEmail(String email);
    boolean existsByEmail(String email);
    boolean existsByUsername(String username);
    long countByRoles_Name(String name); 
}
