package com.gestionnaire.gestion.dto;

import java.util.List;

/** Bulletin calculé d'un élève pour une période : séquence, trimestre ou année. */
public record BulletinResponse(
        Long eleveId,
        String eleveNomComplet,
        String matricule,
        String sexe,
        String dateNaissance,
        String lieuNaissance,
        String nomParent,
        String telephoneParent,
        String classeNom,
        Integer effectifClasse,
        Boolean redoublant,
        String professeurPrincipal,
        /** Période demandée : « Séquence N », « Trimestre N » ou « Annuel » */
        String trimestre,
        /** Titre affiché : « BULLETIN DE NOTES DU 1er TRIMESTRE »... */
        String titre,
        String anneeScolaire,
        /** En-têtes des colonnes de notes (« Séq. 1 », « Trim. 2 »...) ; une seule colonne pour une séquence */
        List<String> colonnes,
        List<String> sequences,
        List<LigneMatiere> matieres,
        List<SousTotal> groupes,
        Double totalPoints,
        Integer totalCoefficients,
        Double moyenneGenerale,
        Integer rang,
        Double moyennePlusForte,
        Double moyennePlusFaible,
        Double moyenneClasse,
        Double tauxReussite,
        String appreciationMoyenne,
        String cote,
        String observation,
        Merites merites,
        List<Rappel> rappels,
        /** Élèves de la classe ayant la moyenne (≥ 10) */
        Integer nombreAdmis,
        /** Sous-totaux du bulletin technique : enseignement général, professionnel, divers */
        List<SousTotal> groupesTechniques,
        /** Moyennes et rangs des trois trimestres de l'année */
        List<Rappel> rappelsTrimestres,
        /** Photo de l'élève (data URL) ou null */
        String photo
) {
    public record LigneMatiere(
            String matiere,
            String groupe,
            String enseignant,
            String competence,
            /** Valeur de chaque colonne (note de séquence ou moyenne de trimestre), null si absente */
            List<Double> notesSequences,
            /** Moyenne de la matière sur la période */
            Double note,
            Integer coefficient,
            Double total,
            Integer rang,
            Double moyenneMin,
            Double moyenneMax,
            Double moyenneClasseMatiere,
            String cote,
            String observation,
            String appreciation
    ) {}

    /** Sous-total d'un groupe de matières (littéraires, scientifiques, complémentaires). */
    public record SousTotal(String groupe, String libelle, Integer totalCoefficients, Double totalPoints,
                            Double moyenne, Integer rang,
                            /** Moyenne de la classe dans ce groupe, plus faible et plus forte */
                            Double moyenneClasse, Double moyenneMin, Double moyenneMax) {}

    public record Merites(boolean tableauHonneur, boolean encouragements, boolean felicitations,
                          boolean avertissementTravail, boolean blameTravail) {}

    /** Rappel d'une moyenne générale d'une sous-période (séquences du trimestre, trimestres de l'année). */
    public record Rappel(String libelle, Double moyenne, Integer rang) {}
}
