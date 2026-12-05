package com.gestionnaire.gestion.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record InscriptionRequest(
        @NotNull(message = "L'élève est obligatoire.") Long eleveId,
        @NotNull(message = "La classe est obligatoire.") Long classeId,
        String anneeScolaire,
        LocalDate dateInscription,
        Boolean redoublant
) {}