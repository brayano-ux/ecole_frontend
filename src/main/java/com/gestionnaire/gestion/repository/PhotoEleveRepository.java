package com.gestionnaire.gestion.repository;

import com.gestionnaire.gestion.entity.PhotoEleve;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface PhotoEleveRepository extends JpaRepository<PhotoEleve, Long> {

    /** Élèves qui ont une photo (sans charger les images). */
    @Query("select p.eleveId from PhotoEleve p")
    List<Long> idsAvecPhoto();
}
