package com.gestionnaire.gestion.repository;

import com.gestionnaire.gestion.entity.AffectationMatiere;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface AffectationMatiereRepository extends JpaRepository<AffectationMatiere, Long> {
    List<AffectationMatiere> findByClasseId(Long classeId);
    Optional<AffectationMatiere> findByClasseIdAndMatiereId(Long classeId, Long matiereId);
}