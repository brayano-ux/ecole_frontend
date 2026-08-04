package com.gestionnaire.gestion.repository;

import com.gestionnaire.gestion.entity.Depense;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepenseRepository extends JpaRepository<Depense, Long> {}