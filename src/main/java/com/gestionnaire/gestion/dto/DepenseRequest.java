package com.gestionnaire.gestion.dto;

import java.time.LocalDate;

public record DepenseRequest(
        String libelle,
        Double montant,
        String categorie,
        LocalDate dateDepense
) {}