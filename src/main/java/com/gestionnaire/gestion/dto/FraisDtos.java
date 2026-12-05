package com.gestionnaire.gestion.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public final class FraisDtos {

    private FraisDtos() {}

    public record FraisResponse(Long id, String anneeScolaire, String niveau, Double montant) {}

    public record FraisRequest(
            String anneeScolaire,
            @NotBlank(message = "Le niveau est obligatoire.") String niveau,
            @NotNull(message = "Le montant est obligatoire.")
            @PositiveOrZero(message = "Le montant ne peut pas être négatif.") Double montant
    ) {}

    /** Situation de paiement d'un élève pour une année. statut : A_JOUR, EN_RETARD ou SANS_TARIF. */
    public record SituationEleve(
            Long eleveId, String eleveNomComplet, String classeNom, String niveau,
            Double attendu, Double paye, Double reste, String statut
    ) {}
}
