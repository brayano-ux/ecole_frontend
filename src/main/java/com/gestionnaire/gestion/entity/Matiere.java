package com.gestionnaire.gestion.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "matieres")
public class Matiere {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String nom;

    @Column(nullable = false)
    private Integer coefficient;

    protected Matiere() {}

    public Matiere(String nom, Integer coefficient) {
        this.nom = nom;
        this.coefficient = coefficient;
    }

    public Long getId() { return id; }
    public String getNom() { return nom; }
    public Integer getCoefficient() { return coefficient; }
    public void setNom(String nom) { this.nom = nom; }
    public void setCoefficient(Integer coefficient) { this.coefficient = coefficient; }
}