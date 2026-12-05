package com.gestionnaire.gestion.repository;

import com.gestionnaire.gestion.entity.Absence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AbsenceRepository extends JpaRepository<Absence, Long> {
    List<Absence> findByAnneeScolaire(String anneeScolaire);
    List<Absence> findByEleveIdAndAnneeScolaire(Long eleveId, String anneeScolaire);
    List<Absence> findByEleveIdAndDateBetween(Long eleveId, LocalDate du, LocalDate au);
    Optional<Absence> findByEleveIdAndDate(Long eleveId, LocalDate date);
    boolean existsByEleveId(Long eleveId);
}
