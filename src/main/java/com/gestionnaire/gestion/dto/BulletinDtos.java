package com.gestionnaire.gestion.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public final class BulletinDtos {

    private BulletinDtos() {}

    /** Infos du conseil enregistrées + heures d'absence relevées dans le module Absences. */
    public record BulletinInfos(
            Long bulletinId, Long eleveId, String trimestre, String anneeScolaire,
            Integer absencesJustifiees, Integer absencesNonJustifiees, Integer retards,
            String discipline, String appreciationGenerale, String decision,
            Integer heuresJustifieesRelevees, Integer heuresNonJustifieesRelevees,
            boolean enregistre,
            Integer exclusionJours, Integer consignesHeures,
            boolean avertissementConduite, boolean blameConduite,
            boolean exclusionDefinitive
    ) {}

    public record LigneDecision(Long eleveId, String eleveNomComplet, Double moyenneGenerale, Integer rang,
                                Boolean redoublant, String decision) {}

    public record DecisionsRequest(
            @NotNull(message = "La classe est obligatoire.") Long classeId,
            @NotBlank(message = "Le trimestre est obligatoire.") String trimestre,
            String anneeScolaire,
            List<@Valid Decision> decisions
    ) {
        public record Decision(@NotNull Long eleveId, String decision) {}
    }
}