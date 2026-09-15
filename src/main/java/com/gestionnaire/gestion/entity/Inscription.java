package com.gestionnaire.gestion.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "inscriptions", uniqueConstraints = @UniqueConstraint(columnNames = {"eleve_id", "annee_scolaire"}))
public class Inscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;
    @Column(nullable = false)

    public Boolean getRedoublant() { return redoublant; }
    public void setRedoublant(Boolean redoublant) { this.redoublant = redoublant; }
    @ManyToOne
    @JoinColumn(name = "classe_id", nullable = false)
    private Classe classe;
    @Column(nullable = false)
    private Boolean redoublant = false;
    @Column(name = "annee_scolaire", nullable = false)
    private String anneeScolaire; // ex: "2026-2027"

    @Column(name = "date_inscription", nullable = false)
    private LocalDate dateInscription;

    protected Inscription() {}

    public Inscription(Eleve eleve, Classe classe, String anneeScolaire, LocalDate dateInscription, Boolean redoublant) {
        this.eleve = eleve;
        this.classe = classe;
        this.anneeScolaire = anneeScolaire;
        this.dateInscription = dateInscription;
        this.redoublant = redoublant;
    }

    public Long getId() { return id; }
    public Eleve getEleve() { return eleve; }
    public Classe getClasse() { return classe; }
    public String getAnneeScolaire() { return anneeScolaire; }
    public LocalDate getDateInscription() { return dateInscription; }

    public void setEleve(Eleve eleve) { this.eleve = eleve; }
    public void setClasse(Classe classe) { this.classe = classe; }
    public void setAnneeScolaire(String anneeScolaire) { this.anneeScolaire = anneeScolaire; }
    public void setDateInscription(LocalDate dateInscription) { this.dateInscription = dateInscription; }
}