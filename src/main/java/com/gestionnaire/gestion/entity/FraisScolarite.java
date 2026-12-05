package com.gestionnaire.gestion.entity;

import jakarta.persistence.*;

/** Montant des frais de scolarité d'un niveau (ex : "6ème") pour une année scolaire. */
@Entity
@Table(name = "frais_scolarite", uniqueConstraints = @UniqueConstraint(
        name = "uk_frais_annee_niveau", columnNames = {"annee_scolaire", "niveau"}))
public class FraisScolarite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "annee_scolaire", nullable = false, length = 9)
    private String anneeScolaire;

    @Column(nullable = false)
    private String niveau;

    @Column(nullable = false)
    private Double montant;

    protected FraisScolarite() {}

    public FraisScolarite(String anneeScolaire, String niveau, Double montant) {
        this.anneeScolaire = anneeScolaire;
        this.niveau = niveau;
        this.montant = montant;
    }

    public Long getId() { return id; }
    public String getAnneeScolaire() { return anneeScolaire; }
    public String getNiveau() { return niveau; }
    public void setNiveau(String niveau) { this.niveau = niveau; }
    public Double getMontant() { return montant; }
    public void setMontant(Double montant) { this.montant = montant; }
}
