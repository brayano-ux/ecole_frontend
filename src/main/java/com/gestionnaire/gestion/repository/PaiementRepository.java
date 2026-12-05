package com.gestionnaire.gestion.repository;

import com.gestionnaire.gestion.entity.Paiement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaiementRepository extends JpaRepository<Paiement, Long> {
    List<Paiement> findByEleveId(Long eleveId);
    boolean existsByEleveId(Long eleveId);
}