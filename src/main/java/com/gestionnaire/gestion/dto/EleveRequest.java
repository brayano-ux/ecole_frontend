package com.gestionnaire.gestion.dto;

import java.time.LocalDate;

public record EleveRequest(
        String nom,
        String prenom,
        LocalDate dateNaissance,
        String sexe,
        String nomParent,
        String telephoneParent,
        String matricule,
        String lieuNaissance
) {}