package com.gestionnaire.gestion.repository;

import com.gestionnaire.gestion.entity.AnneeScolaire;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AnneeScolaireRepository extends JpaRepository<AnneeScolaire, Long> {
    Optional<AnneeScolaire> findByLibelle(String libelle);
    Optional<AnneeScolaire> findFirstByCouranteTrue();
    List<AnneeScolaire> findAllByOrderByLibelleDesc();
}
