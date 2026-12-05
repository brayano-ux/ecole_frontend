package com.gestionnaire.gestion.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

public record DepenseRequest(
        @NotBlank(message = "Le libellé est obligatoire.") String libelle,
        @NotNull(message = "Le montant est obligatoire.") @Positive(message = "Le montant doit être positif.") Double montant,
        @NotBlank(message = "La catégorie est obligatoire.") String categorie,
        @NotNull(message = "La date est obligatoire.") LocalDate dateDepense
) {}