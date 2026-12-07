package com.gestionnaire.gestion.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Informations du conseil de classe pour un bulletin. Absences laissées vides = reprises des absences saisies. */
public record CompletBulletinRequest(
        @NotNull(message = "L'élève est obligatoire.") Long eleveId,
        @NotBlank(message = "Le trimestre est obligatoire.") String trimestre,
        String anneeScolaire,
        @Min(value = 0, message = "Les absences ne peuvent pas être négatives.") Integer absencesJustifiees,
        @Min(value = 0, message = "Les absences ne peuvent pas être négatives.") Integer absencesNonJustifiees,
        @Min(value = 0, message = "Les retards ne peuvent pas être négatifs.") Integer retards,
        String discipline,
        String appreciationGenerale,
        String decision,
        @Min(value = 0, message = "Les jours d'exclusion ne peuvent pas être négatifs.") Integer exclusionJours,
        @Min(value = 0, message = "Les heures de consigne ne peuvent pas être négatives.") Integer consignesHeures,
        Boolean avertissementConduite,
        Boolean blameConduite,
        Boolean exclusionDefinitive,
        /** Modèle du PDF : GENERAL (par défaut) ou TECHNIQUE */
        String modele
) {}