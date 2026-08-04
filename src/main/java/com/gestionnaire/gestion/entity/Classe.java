package com.gestionnaire.gestion.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "classes")
public class Classe {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nom; // ex: "6ème A"
    @ManyToOne
    @JoinColumn(name = "professeur_principal_id")
    private Enseignant professeurPrincipal;

    public Enseignant getProfesseurPrincipal() { return professeurPrincipal; }
    public void setProfesseurPrincipal(Enseignant professeurPrincipal) { this.professeurPrincipal = professeurPrincipal; }
    @Column(nullable = false)
    private String niveau; // ex: "6ème"

    protected Classe() {}

    public Classe(String nom, String niveau) {
        this.nom = nom;
        this.niveau = niveau;
    }

    public Long getId() { return id; }
    public String getNom() { return nom; }
    public String getNiveau() { return niveau; }
    public void setNom(String nom) { this.nom = nom; }
    public void setNiveau(String niveau) { this.niveau = niveau; }
}