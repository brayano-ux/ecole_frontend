package com.gestionnaire.gestion.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "depenses")
public class Depense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String libelle; // ex: "Achat de craies", "Réparation portail"

    @Column(nullable = false)
    private Double montant;

    @Column(nullable = false)
    private String categorie; // "Fournitures", "Maintenance", "Salaires", "Autre"

    @Column(name = "date_depense", nullable = false)
    private LocalDate dateDepense;

    protected Depense() {}

    public Depense(String libelle, Double montant, String categorie, LocalDate dateDepense) {
        this.libelle = libelle;
        this.montant = montant;
        this.categorie = categorie;
        this.dateDepense = dateDepense;
    }

    public Long getId() { return id; }
    public String getLibelle() { return libelle; }
    public Double getMontant() { return montant; }
    public String getCategorie() { return categorie; }
    public LocalDate getDateDepense() { return dateDepense; }

    public void setLibelle(String libelle) { this.libelle = libelle; }
    public void setMontant(Double montant) { this.montant = montant; }
    public void setCategorie(String categorie) { this.categorie = categorie; }
    public void setDateDepense(LocalDate dateDepense) { this.dateDepense = dateDepense; }
}