package com.gestionnaire.gestion.repository;

import com.gestionnaire.gestion.entity.Classe;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClasseRepository extends JpaRepository<Classe, Long> {
    List<Classe> findByProfesseurPrincipalId(Long enseignantId);
}