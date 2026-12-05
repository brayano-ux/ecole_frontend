package com.gestionnaire.gestion.dto;

import java.time.LocalDate;

public record PaiementResponse(
        Long id,
        Long eleveId,
        String eleveNomComplet,
        Double montant,
        String motif,
        String modePaiement,
        LocalDate datePaiement,
        String anneeScolaire
) {}