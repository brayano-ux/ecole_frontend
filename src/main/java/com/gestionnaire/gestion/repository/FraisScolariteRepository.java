package com.gestionnaire.gestion.repository;

import com.gestionnaire.gestion.entity.FraisScolarite;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FraisScolariteRepository extends JpaRepository<FraisScolarite, Long> {
    List<FraisScolarite> findByAnneeScolaire(String anneeScolaire);
    Optional<FraisScolarite> findByAnneeScolaireAndNiveau(String anneeScolaire, String niveau);
}
