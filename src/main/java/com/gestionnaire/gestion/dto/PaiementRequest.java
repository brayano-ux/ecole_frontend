package com.gestionnaire.gestion.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

public record PaiementRequest(
        @NotNull(message = "Veuillez sélectionner un élève.") Long eleveId,
        @NotNull(message = "Le montant est obligatoire.") @Positive(message = "Le montant doit être positif.") Double montant,
        @NotBlank(message = "Le motif est obligatoire.") String motif,
        @NotBlank(message = "Le mode de paiement est obligatoire.") String modePaiement,
        @NotNull(message = "La date de paiement est obligatoire.") LocalDate datePaiement,
        String anneeScolaire
) {}