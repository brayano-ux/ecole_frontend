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
    private Integer coefficient = 1;

    protected Matiere() {}

    public Matiere(String nom) {
        this.nom = nom;
        this.coefficient = 1;
    }

    public Matiere(String nom, Integer coefficient) {
        this.nom = nom;
        this.coefficient = (coefficient != null) ? coefficient : 1;
    }

    public Long getId() {
        return id;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public Integer getCoefficient() {
        return coefficient;
    }

    public void setCoefficient(Integer coefficient) {
        this.coefficient = coefficient;
    }

    /** Groupe sur le bulletin (voir BulletinService.GROUPES) ; null pour les anciennes matières = complémentaire. */
    @Column(name = "groupe", length = 20)
    private String groupe;

    public String getGroupe() { return groupe; }
    public void setGroupe(String groupe) { this.groupe = groupe; }
}