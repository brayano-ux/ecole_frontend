package com.gestionnaire.gestion.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDate;

public record EleveRequest(
        @NotBlank(message = "Le nom est obligatoire.") String nom,
        @NotBlank(message = "Le prénom est obligatoire.") String prenom,
        @Past(message = "La date de naissance doit être dans le passé.") LocalDate dateNaissance,
        @NotBlank(message = "Le sexe est obligatoire.")
        @Pattern(regexp = "M|F", message = "Le sexe doit être M ou F.") String sexe,
        String nomParent,
        String telephoneParent,
        String matricule,
        String lieuNaissance
) {}