package com.gestionnaire.gestion.entity;

import jakarta.persistence.*;

import java.time.LocalDate;

/**
 * Année scolaire (ex : "2026-2027"). Le libellé est la clé utilisée par les inscriptions,
 * notes, bulletins et paiements. Une seule année est "courante" à la fois.
 */
@Entity
@Table(name = "annees_scolaires")
public class AnneeScolaire {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 9)
    private String libelle;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "fin_trimestre1", nullable = false)
    private LocalDate finTrimestre1;

    @Column(name = "fin_trimestre2", nullable = false)
    private LocalDate finTrimestre2;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    @Column(nullable = false)
    private Boolean courante = false;

    protected AnneeScolaire() {}

    public AnneeScolaire(String libelle, LocalDate dateDebut, LocalDate finTrimestre1, LocalDate finTrimestre2, LocalDate dateFin) {
        this.libelle = libelle;
        this.dateDebut = dateDebut;
        this.finTrimestre1 = finTrimestre1;
        this.finTrimestre2 = finTrimestre2;
        this.dateFin = dateFin;
    }

    /** Dates par défaut : 1er septembre → 30 juin, trimestres coupés au 20 décembre et au 31 mars. */
    public static AnneeScolaire parDefaut(String libelle) {
        int debut = Integer.parseInt(libelle.substring(0, 4));
        return new AnneeScolaire(
                libelle,
                LocalDate.of(debut, 9, 1),
                LocalDate.of(debut, 12, 20),
                LocalDate.of(debut + 1, 3, 31),
                LocalDate.of(debut + 1, 6, 30)
        );
    }

    public boolean contient(LocalDate date) {
        return date != null && !date.isBefore(dateDebut) && !date.isAfter(dateFin);
    }

    /** Trimestre d'une date de l'année ("Trimestre 1/2/3"), ou null si hors de l'année. */
    public String trimestreDe(LocalDate date) {
        if (!contient(date)) return null;
        if (!date.isAfter(finTrimestre1)) return "Trimestre 1";
        if (!date.isAfter(finTrimestre2)) return "Trimestre 2";
        return "Trimestre 3";
    }

    public LocalDate debutTrimestre(String trimestre) {
        return switch (trimestre) {
            case "Trimestre 2" -> finTrimestre1.plusDays(1);
            case "Trimestre 3" -> finTrimestre2.plusDays(1);
            default -> dateDebut;
        };
    }

    public LocalDate finTrimestre(String trimestre) {
        return switch (trimestre) {
            case "Trimestre 1" -> finTrimestre1;
            case "Trimestre 2" -> finTrimestre2;
            default -> dateFin;
        };
    }

    /**
     * Début de la période d'un bulletin : un trimestre, ou une séquence
     * (1re séquence = 1re moitié du trimestre, 2e séquence = 2e moitié).
     */
    public LocalDate debutPeriode(String periode) {
        String trimestre = com.gestionnaire.gestion.service.Sequences.estTrimestre(periode)
                ? periode : com.gestionnaire.gestion.service.Sequences.trimestreDe(periode);
        if (trimestre == null) return dateDebut;
        if (trimestre.equals(periode) || premiereSequence(periode)) return debutTrimestre(trimestre);
        return milieu(trimestre).plusDays(1);
    }

    public LocalDate finPeriode(String periode) {
        String trimestre = com.gestionnaire.gestion.service.Sequences.estTrimestre(periode)
                ? periode : com.gestionnaire.gestion.service.Sequences.trimestreDe(periode);
        if (trimestre == null) return dateFin;
        if (trimestre.equals(periode) || !premiereSequence(periode)) return finTrimestre(trimestre);
        return milieu(trimestre);
    }

    private static boolean premiereSequence(String sequence) {
        // Séquences 1, 3, 5 ouvrent leur trimestre
        char dernier = sequence.charAt(sequence.length() - 1);
        return dernier == '1' || dernier == '3' || dernier == '5';
    }

    private LocalDate milieu(String trimestre) {
        LocalDate debut = debutTrimestre(trimestre);
        long jours = java.time.temporal.ChronoUnit.DAYS.between(debut, finTrimestre(trimestre));
        return debut.plusDays(jours / 2);
    }

    public Long getId() { return id; }
    public String getLibelle() { return libelle; }
    public LocalDate getDateDebut() { return dateDebut; }
    public LocalDate getFinTrimestre1() { return finTrimestre1; }
    public LocalDate getFinTrimestre2() { return finTrimestre2; }
    public LocalDate getDateFin() { return dateFin; }
    public Boolean getCourante() { return courante; }

    public void setDateDebut(LocalDate dateDebut) { this.dateDebut = dateDebut; }
    public void setFinTrimestre1(LocalDate finTrimestre1) { this.finTrimestre1 = finTrimestre1; }
    public void setFinTrimestre2(LocalDate finTrimestre2) { this.finTrimestre2 = finTrimestre2; }
    public void setDateFin(LocalDate dateFin) { this.dateFin = dateFin; }
    public void setCourante(Boolean courante) { this.courante = courante; }
}
