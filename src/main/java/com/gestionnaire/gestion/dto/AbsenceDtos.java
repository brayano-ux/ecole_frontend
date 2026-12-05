package com.gestionnaire.gestion.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

public final class AbsenceDtos {

    private AbsenceDtos() {}

    public record AbsenceResponse(
            Long id, Long eleveId, String eleveNomComplet, String classeNom,
            LocalDate date, Integer heures, Boolean justifiee, String motif, String anneeScolaire
    ) {}

    public record AbsenceModification(
            @NotNull(message = "Le nombre d'heures est obligatoire.")
            @Min(value = 1, message = "Le nombre d'heures doit être au moins 1.")
            @Max(value = 12, message = "Le nombre d'heures ne peut pas dépasser 12.") Integer heures,
            Boolean justifiee,
            String motif
    ) {}

    /** Appel d'une classe pour un jour : la liste des absents remplace celle déjà saisie pour ce jour. */
    public record AppelRequest(
            @NotNull(message = "La classe est obligatoire.") Long classeId,
            @NotNull(message = "La date est obligatoire.") LocalDate date,
            List<@Valid Absent> absents
    ) {
        public record Absent(
                @NotNull Long eleveId,
                @NotNull(message = "Le nombre d'heures est obligatoire.")
                @Min(value = 1, message = "Le nombre d'heures doit être au moins 1.")
                @Max(value = 12, message = "Le nombre d'heures ne peut pas dépasser 12.") Integer heures,
                Boolean justifiee,
                String motif
        ) {}
    }

    /** Ligne de la feuille d'appel : un élève de la classe et son absence éventuelle ce jour-là. */
    public record LigneAppel(Long eleveId, String eleveNomComplet, boolean absent, Integer heures, Boolean justifiee, String motif) {}
}
