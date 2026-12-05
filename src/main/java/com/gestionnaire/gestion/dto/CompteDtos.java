package com.gestionnaire.gestion.dto;

import com.gestionnaire.gestion.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** DTO de gestion des comptes utilisateurs. */
public final class CompteDtos {

    private CompteDtos() {}

    public record CompteResponse(Long id, String nom, String email, String role) {}

    public record CompteCreation(
            @NotBlank(message = "Le nom est obligatoire.") String nom,
            @NotBlank(message = "L'email est obligatoire.") @Email(message = "Email invalide.") String email,
            @NotNull(message = "Le rôle est obligatoire.") Role role,
            @NotBlank(message = "Le mot de passe est obligatoire.")
            @Size(min = 8, message = "Le mot de passe doit contenir au moins 8 caractères.") String motDePasse
    ) {}

    public record CompteModification(
            @NotBlank(message = "Le nom est obligatoire.") String nom,
            @NotBlank(message = "L'email est obligatoire.") @Email(message = "Email invalide.") String email,
            @NotNull(message = "Le rôle est obligatoire.") Role role
    ) {}

    public record NouveauMotDePasse(
            @NotBlank(message = "Le mot de passe est obligatoire.")
            @Size(min = 8, message = "Le mot de passe doit contenir au moins 8 caractères.") String motDePasse
    ) {}

    public record ChangementMotDePasse(
            @NotBlank(message = "Le mot de passe actuel est obligatoire.") String ancienMotDePasse,
            @NotBlank(message = "Le nouveau mot de passe est obligatoire.")
            @Size(min = 8, message = "Le nouveau mot de passe doit contenir au moins 8 caractères.") String nouveauMotDePasse
    ) {}
}
