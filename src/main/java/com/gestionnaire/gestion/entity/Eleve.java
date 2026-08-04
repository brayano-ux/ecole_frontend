package com.gestionnaire.gestion.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "eleves")
public class Eleve {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nom;

    @Column(nullable = false)
    private String prenom;
    @Column(unique = true)
    private String matricule;

    @Column(name = "lieu_naissance")
    private String lieuNaissance;

    @Column(name = "date_naissance")
    private LocalDate dateNaissance;

    @Column(nullable = false)
    private String sexe; // "M" ou "F"

    @Column(name = "nom_parent")
    private String nomParent;

    @Column(name = "telephone_parent")
    private String telephoneParent;

    protected Eleve() {}

    public Eleve(String nom, String prenom, LocalDate dateNaissance, String sexe, String nomParent, String telephoneParent, String matricule, String lieuNaissance) {
        this.nom = nom;
        this.prenom = prenom;
        this.dateNaissance = dateNaissance;
        this.sexe = sexe;
        this.nomParent = nomParent;
        this.telephoneParent = telephoneParent;
        this.matricule = matricule;
        this.lieuNaissance = lieuNaissance;
    }

    public Long getId() { return id; }
    public String getNom() { return nom; }
    public String getPrenom() { return prenom; }
    public LocalDate getDateNaissance() { return dateNaissance; }
    public String getSexe() { return sexe; }
    public String getNomParent() { return nomParent; }
    public String getTelephoneParent() { return telephoneParent; }
    public String getMatricule() { return matricule; }
    public void setMatricule(String matricule) { this.matricule = matricule; }
    public String getLieuNaissance() { return lieuNaissance; }
    public void setLieuNaissance(String lieuNaissance) { this.lieuNaissance = lieuNaissance; }
    public void setNom(String nom) { this.nom = nom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }
    public void setDateNaissance(LocalDate dateNaissance) { this.dateNaissance = dateNaissance; }
    public void setSexe(String sexe) { this.sexe = sexe; }
    public void setNomParent(String nomParent) { this.nomParent = nomParent; }
    public void setTelephoneParent(String telephoneParent) { this.telephoneParent = telephoneParent; }
}