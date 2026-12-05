package com.gestionnaire.gestion.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record EnseignantRequest(
        @NotBlank(message = "Le nom est obligatoire.") String nom,
        @NotBlank(message = "Le prénom est obligatoire.") String prenom,
        @NotBlank(message = "La spécialité est obligatoire.") String matiere,
        @NotBlank(message = "Le téléphone est obligatoire.") String telephone,
        @Email(message = "Email invalide.") String email
) {}