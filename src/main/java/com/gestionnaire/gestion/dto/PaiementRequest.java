package com.gestionnaire.gestion.dto;

import java.time.LocalDate;

public record PaiementRequest(
        Long eleveId,
        Double montant,
        String motif,
        String modePaiement,
        LocalDate datePaiement
) {}