package com.gestionnaire.gestion.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "enseignants")
public class Enseignant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nom;

    @Column(nullable = false)
    private String prenom;

    @Column(nullable = false)
    private String matiere;

    @Column(nullable = false)
    private String telephone;

    @Column(unique = true)
    private String email;

    protected Enseignant() {}

    public Enseignant(String nom, String prenom, String matiere, String telephone, String email) {
        this.nom = nom;
        this.prenom = prenom;
        this.matiere = matiere;
        this.telephone = telephone;
        this.email = email;
    }

    public Long getId() { return id; }
    public String getNom() { return nom; }
    public String getPrenom() { return prenom; }
    public String getMatiere() { return matiere; }
    public String getTelephone() { return telephone; }
    public String getEmail() { return email; }

    public void setNom(String nom) { this.nom = nom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }
    public void setMatiere(String matiere) { this.matiere = matiere; }
    public void setTelephone(String telephone) { this.telephone = telephone; }
    public void setEmail(String email) { this.email = email; }
}