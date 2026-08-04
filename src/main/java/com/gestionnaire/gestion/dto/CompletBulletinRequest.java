package com.gestionnaire.gestion.dto;

public record CompletBulletinRequest(
        Long eleveId,
        String trimestre,
        String anneeScolaire,
        Integer absencesJustifiees,
        Integer absencesNonJustifiees,
        Integer retards,
        String discipline,
        String appreciationGenerale,
        String decision
) {}