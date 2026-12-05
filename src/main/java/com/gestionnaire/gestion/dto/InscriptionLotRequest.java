package com.gestionnaire.gestion.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Réinscription de plusieurs élèves dans une classe pour une année. */
public record InscriptionLotRequest(
        @NotNull(message = "La classe est obligatoire.") Long classeId,
        String anneeScolaire,
        @NotEmpty(message = "Sélectionnez au moins un élève.") List<@Valid Ligne> eleves
) {
    public record Ligne(@NotNull Long eleveId, Boolean redoublant) {}
}