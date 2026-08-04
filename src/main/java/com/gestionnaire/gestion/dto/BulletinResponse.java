package com.gestionnaire.gestion.dto;

import java.util.List;

public record BulletinResponse(
        Long eleveId,
        String eleveNomComplet,
        String matricule,
        String sexe,
        String dateNaissance,
        String lieuNaissance,
        String classeNom,
        Integer effectifClasse,
        Boolean redoublant,
        String professeurPrincipal,
        String trimestre,
        String anneeScolaire,
        List<LigneMatiere> matieres,
        Double totalPoints,
        Integer totalCoefficients,
        Double moyenneGenerale,
        Integer rang,
        Double moyennePlusForte,
        Double moyennePlusFaible,
        Double moyenneClasse
) {
    public record LigneMatiere(
            String matiere,
            Double note,
            Integer coefficient,
            Double total,
            Double moyenneClasseMatiere,
            String appreciation,
            String enseignant
    ) {}
}