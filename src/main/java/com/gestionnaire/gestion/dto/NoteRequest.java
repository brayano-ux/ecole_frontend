package com.gestionnaire.gestion.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record NoteRequest(
        @NotNull(message = "Veuillez sélectionner un élève.") Long eleveId,
        @NotNull(message = "Veuillez sélectionner une matière.") Long matiereId,
        @NotNull(message = "La note est obligatoire.")
        @DecimalMin(value = "0", message = "La note doit être comprise entre 0 et 20.")
        @DecimalMax(value = "20", message = "La note doit être comprise entre 0 et 20.") Double valeur,
        @NotBlank(message = "La séquence est obligatoire.") String sequence,
        String anneeScolaire
) {}