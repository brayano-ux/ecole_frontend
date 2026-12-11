package com.gestionnaire.gestion.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Création / modification d'une matière avec son coefficient dans chaque classe.
 * classes : obligatoire à la création ; en modification, null = ne pas toucher aux classes,
 * une liste = les classes listées sont créées ou mises à jour, les autres retirées.
 */
public record MatiereRequest(
        @NotBlank(message = "Le nom de la matière est obligatoire.") String nom,
        @Min(value = 1, message = "Le coefficient doit être au moins 1.")
        @Max(value = 20, message = "Le coefficient ne peut pas dépasser 20.") Integer coefficient,
        @Valid List<ClasseCoefficient> classes,
        /** Obligatoire : GENERAL, TECHNIQUE, SCIENTIFIQUE, PROFESSIONNEL, COMPLEMENTAIRE, DIVERS (ou LITTERAIRE) */
        String groupe
) {
    public record ClasseCoefficient(
            @NotNull(message = "La classe est obligatoire.") Long classeId,
            @NotNull(message = "Le coefficient est obligatoire pour chaque classe.")
            @Min(value = 1, message = "Le coefficient doit être au moins 1.")
            @Max(value = 20, message = "Le coefficient ne peut pas dépasser 20.") Integer coefficient,
            Long enseignantId,
            String competence
    ) {}
}
