package com.gestionnaire.gestion.repository;

import com.gestionnaire.gestion.entity.Enseignant;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EnseignantRepository extends JpaRepository<Enseignant, Long> {}