package com.gestionnaire.gestion.repository;

import com.gestionnaire.gestion.entity.Bulletin;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface BulletinRepository extends JpaRepository<Bulletin, Long> {
    Optional<Bulletin> findByEleveIdAndTrimestreAndAnneeScolaire(Long eleveId, String trimestre, String anneeScolaire);
}