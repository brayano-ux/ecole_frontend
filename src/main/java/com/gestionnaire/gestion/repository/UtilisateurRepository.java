package com.gestionnaire.gestion.repository;


import com.gestionnaire.gestion.entity.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;


public interface UtilisateurRepository extends JpaRepository<Utilisateur,Long>{

}