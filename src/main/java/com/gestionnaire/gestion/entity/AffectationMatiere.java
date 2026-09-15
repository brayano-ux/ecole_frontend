package com.gestionnaire.gestion.entity;

import jakarta.persistence.*;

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
    public void setCoefficient(Integer coefficient) { this.coefficient = coefficient; }
}