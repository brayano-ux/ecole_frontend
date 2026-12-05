package com.gestionnaire.gestion.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "notes", uniqueConstraints = @UniqueConstraint(
        name = "uk_note_eleve_matiere_sequence", columnNames = {"eleve_id", "matiere_id", "sequence", "annee_scolaire"}))
public class Note {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @ManyToOne
    @JoinColumn(name = "matiere_id", nullable = false)
    private Matiere matiere;

    @Column(nullable = false)
    private Double valeur;

    @Column(nullable = false)
    private String sequence; // "Séquence 1" à "Séquence 6"

    @Column(name = "annee_scolaire", nullable = false)
    private String anneeScolaire;

    protected Note() {}

    public Note(Eleve eleve, Matiere matiere, Double valeur, String sequence, String anneeScolaire) {
        this.eleve = eleve;
        this.matiere = matiere;
        this.valeur = valeur;
        this.sequence = sequence;
        this.anneeScolaire = anneeScolaire;
    }

    public Long getId() { return id; }
    public Eleve getEleve() { return eleve; }
    public Matiere getMatiere() { return matiere; }
    public Double getValeur() { return valeur; }
    public String getSequence() { return sequence; }
    public String getAnneeScolaire() { return anneeScolaire; }

    public void setEleve(Eleve eleve) { this.eleve = eleve; }
    public void setMatiere(Matiere matiere) { this.matiere = matiere; }
    public void setValeur(Double valeur) { this.valeur = valeur; }
    public void setSequence(String sequence) { this.sequence = sequence; }
    public void setAnneeScolaire(String anneeScolaire) { this.anneeScolaire = anneeScolaire; }
}