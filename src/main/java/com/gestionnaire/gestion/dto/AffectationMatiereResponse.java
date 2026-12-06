package com.gestionnaire.gestion.dto;

public record AffectationMatiereResponse(
        Long id, Long classeId, String classeNom, Long matiereId, String matiereNom,
        Integer coefficient, Long enseignantId, String enseignantNom, String competence
) {}