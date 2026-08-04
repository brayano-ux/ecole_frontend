package com.gestionnaire.gestion.dto;

import java.time.LocalDate;

public record DepenseResponse(
        Long id,
        String libelle,
        Double montant,
        String categorie,
        LocalDate dateDepense
) {}