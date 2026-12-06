package com.gestionnaire.gestion.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AffectationMatiereRequest(
        @NotNull(message = "La classe est obligatoire.") Long classeId,
        @NotNull(message = "La matière est obligatoire.") Long matiereId,
        @NotNull(message = "Le coefficient est obligatoire.")
        @Min(value = 1, message = "Le coefficient doit être au moins 1.")
        @Max(value = 20, message = "Le coefficient ne peut pas dépasser 20.") Integer coefficient,
        Long enseignantId,
        /** null = inchangée */
        String competence
) {}