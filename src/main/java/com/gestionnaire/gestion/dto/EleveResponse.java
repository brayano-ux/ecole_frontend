package com.gestionnaire.gestion.dto;

import java.time.LocalDate;

public record EleveResponse(
        Long id,
        String nom,
        String prenom,
        LocalDate dateNaissance,
        String sexe,
        String nomParent,
        String telephoneParent,
        String matricule,
        String lieuNaissance,
        /** L'élève a une photo (null quand l'information n'a pas été chargée) */
        Boolean aPhoto
) {}