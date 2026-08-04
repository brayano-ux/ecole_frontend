package com.gestionnaire.gestion.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "recettes")
public class Recette {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String libelle; // ex: "Subvention communale", "Vente uniformes"

    @Column(nullable = false)
    private Double montant;

    @Column(nullable = false)
    private String source; // "Subvention", "Frais annexes", "Don", "Autre"

    @Column(name = "date_recette", nullable = false)
    private LocalDate dateRecette;

    protected Recette() {}

    public Recette(String libelle, Double montant, String source, LocalDate dateRecette) {
        this.libelle = libelle;
        this.montant = montant;
        this.source = source;
        this.dateRecette = dateRecette;
    }

    public Long getId() { return id; }
    public String getLibelle() { return libelle; }
    public Double getMontant() { return montant; }
    public String getSource() { return source; }
    public LocalDate getDateRecette() { return dateRecette; }

    public void setLibelle(String libelle) { this.libelle = libelle; }
    public void setMontant(Double montant) { this.montant = montant; }
    public void setSource(String source) { this.source = source; }
    public void setDateRecette(LocalDate dateRecette) { this.dateRecette = dateRecette; }
}