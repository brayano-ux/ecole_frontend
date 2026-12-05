package com.gestionnaire.gestion.entity;

import jakarta.persistence.*;

import java.time.LocalDate;

/** Absence d'un élève un jour donné, en heures de cours manquées. */
@Entity
@Table(name = "absences", uniqueConstraints = @UniqueConstraint(
        name = "uk_absence_eleve_date", columnNames = {"eleve_id", "date_absence"}))
public class Absence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @Column(name = "date_absence", nullable = false)
    private LocalDate date;

    @Column(nullable = false)
    private Integer heures;

    @Column(nullable = false)
    private Boolean justifiee = false;

    @Column
    private String motif;

    @Column(name = "annee_scolaire", nullable = false, length = 9)
    private String anneeScolaire;

    protected Absence() {}

    public Absence(Eleve eleve, LocalDate date, Integer heures, Boolean justifiee, String motif, String anneeScolaire) {
        this.eleve = eleve;
        this.date = date;
        this.heures = heures;
        this.justifiee = justifiee;
        this.motif = motif;
        this.anneeScolaire = anneeScolaire;
    }

    public Long getId() { return id; }
    public Eleve getEleve() { return eleve; }
    public LocalDate getDate() { return date; }
    public Integer getHeures() { return heures; }
    public Boolean getJustifiee() { return justifiee; }
    public String getMotif() { return motif; }
    public String getAnneeScolaire() { return anneeScolaire; }

    public void setHeures(Integer heures) { this.heures = heures; }
    public void setJustifiee(Boolean justifiee) { this.justifiee = justifiee; }
    public void setMotif(String motif) { this.motif = motif; }
}
