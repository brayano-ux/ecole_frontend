package com.gestionnaire.gestion.repository;

import com.gestionnaire.gestion.entity.Recette;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecetteRepository extends JpaRepository<Recette, Long> {}