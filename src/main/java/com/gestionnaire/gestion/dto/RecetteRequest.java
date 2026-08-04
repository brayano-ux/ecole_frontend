package com.gestionnaire.gestion.dto;

import java.time.LocalDate;

public record RecetteRequest(
        String libelle,
        Double montant,
        String source,
        LocalDate dateRecette
) {}