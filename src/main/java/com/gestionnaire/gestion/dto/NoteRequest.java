package com.gestionnaire.gestion.dto;

public record NoteRequest(
        Long eleveId,
        Long matiereId,
        Double valeur,
        String trimestre,
        String anneeScolaire
) {}