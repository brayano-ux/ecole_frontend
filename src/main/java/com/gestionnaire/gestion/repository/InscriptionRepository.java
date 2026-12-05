package com.gestionnaire.gestion.repository;

import com.gestionnaire.gestion.entity.Inscription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InscriptionRepository extends JpaRepository<Inscription, Long> {
    List<Inscription> findByAnneeScolaire(String anneeScolaire);
    Optional<Inscription> findByEleveIdAndAnneeScolaire(Long eleveId, String anneeScolaire);
    List<Inscription> findByClasseIdAndAnneeScolaire(Long classeId, String anneeScolaire);
    boolean existsByEleveId(Long eleveId);
    boolean existsByClasseId(Long classeId);
}