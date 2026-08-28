package com.gestionnaire.gestion.dto.dashboard;

public record FinanceData(
        Double totalEncaisseMois,
        Double totalDepensesMois,
        Double solde,
        Double tauxRecouvrement,
        Integer elevesAJour,
        Integer elevesEnRetard
) {}