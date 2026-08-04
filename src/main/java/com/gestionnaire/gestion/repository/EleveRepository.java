package com.gestionnaire.gestion.repository;

import com.gestionnaire.gestion.entity.Eleve;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EleveRepository extends JpaRepository<Eleve, Long> {
    List<Eleve> findByNomContainingIgnoreCase(String nom);
}