package com.gestionnaire.gestion.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public final class AnneeDtos {

    private AnneeDtos() {}

    public record AnneeResponse(
            Long id, String libelle, LocalDate dateDebut, LocalDate finTrimestre1,
            LocalDate finTrimestre2, LocalDate dateFin, Boolean courante
    ) {}

    public record AnneeRequest(
            @NotBlank(message = "Le libellé est obligatoire (ex : 2026-2027).") String libelle,
            @NotNull(message = "La date de début est obligatoire.") LocalDate dateDebut,
            @NotNull(message = "La fin du trimestre 1 est obligatoire.") LocalDate finTrimestre1,
            @NotNull(message = "La fin du trimestre 2 est obligatoire.") LocalDate finTrimestre2,
            @NotNull(message = "La date de fin est obligatoire.") LocalDate dateFin
    ) {}
}
