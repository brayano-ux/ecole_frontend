package com.gestionnaire.gestion.entity;

import jakarta.persistence.*;

/** Matière enseignée dans une classe : son coefficient pour cette classe et l'enseignant qui la donne. */
@Entity
@Table(name = "affectations_matiere", uniqueConstraints = @UniqueConstraint(columnNames = {"classe_id", "matiere_id"}))
public class AffectationMatiere {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "classe_id", nullable = false)
    private Classe classe;

    @ManyToOne
    @JoinColumn(name = "matiere_id", nullable = false)
    private Matiere matiere;

    @Column(nullable = false)
    private Integer coefficient;

    @ManyToOne
    @JoinColumn(name = "enseignant_id")
    private Enseignant enseignant;

    protected AffectationMatiere() {}

    public AffectationMatiere(Classe classe, Matiere matiere, Integer coefficient) {
        this.classe = classe;
        this.matiere = matiere;
        this.coefficient = coefficient;
    }

    public Long getId() { return id; }
    public Classe getClasse() { return classe; }
    public Matiere getMatiere() { return matiere; }
    public Integer getCoefficient() { return coefficient; }
    public Enseignant getEnseignant() { return enseignant; }
    public void setCoefficient(Integer coefficient) { this.coefficient = coefficient; }
    public void setEnseignant(Enseignant enseignant) { this.enseignant = enseignant; }

    /** Compétence évaluée dans cette classe (affichée sur le bulletin), facultative. */
    @Column(name = "competence", length = 500)
    private String competence;

    public String getCompetence() { return competence; }
    public void setCompetence(String competence) { this.competence = competence; }
}
