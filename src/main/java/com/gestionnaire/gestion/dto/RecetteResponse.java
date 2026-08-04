package com.gestionnaire.gestion.dto;

import java.time.LocalDate;

public record RecetteResponse(
        Long id,
        String libelle,
        Double montant,
        String source,
        LocalDate dateRecette
) {}