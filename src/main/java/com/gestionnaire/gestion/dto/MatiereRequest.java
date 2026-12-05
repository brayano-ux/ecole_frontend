package com.gestionnaire.gestion.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record MatiereRequest(
        @NotBlank(message = "Le nom de la matière est obligatoire.") String nom,
        @Min(value = 1, message = "Le coefficient doit être au moins 1.")
        @Max(value = 20, message = "Le coefficient ne peut pas dépasser 20.") Integer coefficient
) {}