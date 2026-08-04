package com.gestionnaire.gestion.dto;

public record NoteResponse(
        Long id,
        Long eleveId,
        String eleveNomComplet,
        Long matiereId,
        String matiereNom,
        Integer coefficient,
        Double valeur,
        String trimestre,
        String anneeScolaire
) {}