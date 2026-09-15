package com.gestionnaire.gestion.dto;

public record NoteResponse(
        Long id,
        Long eleveId,
        String eleveNomComplet,
        String classeNom,
        Long matiereId,
        String matiereNom,
        Integer coefficient,
        Double valeur,
        String sequence,
        String anneeScolaire
) {}