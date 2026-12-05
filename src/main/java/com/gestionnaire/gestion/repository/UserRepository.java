package com.gestionnaire.gestion.repository;

import com.gestionnaire.gestion.entity.Role;
import com.gestionnaire.gestion.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    Optional<User> findByEnseignantId(Long enseignantId);
    long countByRole(Role role);
}
