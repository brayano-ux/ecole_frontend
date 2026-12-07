package com.gestionnaire.gestion.entity;

import jakarta.persistence.*;

/**
 * Informations du conseil de classe pour un élève et un trimestre (absences, discipline,
 * appréciation, décision) et le dernier PDF généré. Un seul bulletin par élève, trimestre et année.
 */
@Entity
@Table(name = "bulletins", uniqueConstraints = @UniqueConstraint(
        name = "uk_bulletin_eleve_trimestre_annee", columnNames = {"eleve_id", "trimestre", "annee_scolaire"}))
public class Bulletin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @Column(nullable = false)
    private String trimestre;

    @Column(name = "annee_scolaire", nullable = false)
    private String anneeScolaire;

    @Column(name = "absences_justifiees")
    private Integer absencesJustifiees = 0;

    @Column(name = "absences_non_justifiees")
    private Integer absencesNonJustifiees = 0;

    @Column
    private Integer retards = 0;

    @Column(columnDefinition = "TEXT")
    private String discipline;

    @Column(name = "appreciation_generale", columnDefinition = "TEXT")
    private String appreciationGenerale;

    @Column(columnDefinition = "TEXT")
    private String decision;

    @Lob
    @Column(name = "pdf_data", columnDefinition = "LONGBLOB")
    private byte[] pdfData;

    protected Bulletin() {}

    public Bulletin(Eleve eleve, String trimestre, String anneeScolaire) {
        this.eleve = eleve;
        this.trimestre = trimestre;
        this.anneeScolaire = anneeScolaire;
    }

    public Bulletin(Eleve eleve, String trimestre, String anneeScolaire, Integer absencesJustifiees,
                    Integer absencesNonJustifiees, Integer retards, String discipline,
                    String appreciationGenerale, String decision) {
        this(eleve, trimestre, anneeScolaire);
        this.absencesJustifiees = absencesJustifiees;
        this.absencesNonJustifiees = absencesNonJustifiees;
        this.retards = retards;
        this.discipline = discipline;
        this.appreciationGenerale = appreciationGenerale;
        this.decision = decision;
    }

    public Long getId() { return id; }
    public Eleve getEleve() { return eleve; }
    public String getTrimestre() { return trimestre; }
    public String getAnneeScolaire() { return anneeScolaire; }
    public Integer getAbsencesJustifiees() { return absencesJustifiees; }
    public Integer getAbsencesNonJustifiees() { return absencesNonJustifiees; }
    public Integer getRetards() { return retards; }
    public String getDiscipline() { return discipline; }
    public String getAppreciationGenerale() { return appreciationGenerale; }
    public String getDecision() { return decision; }
    public byte[] getPdfData() { return pdfData; }

    public void setAbsencesJustifiees(Integer absencesJustifiees) { this.absencesJustifiees = absencesJustifiees; }
    public void setAbsencesNonJustifiees(Integer absencesNonJustifiees) { this.absencesNonJustifiees = absencesNonJustifiees; }
    public void setRetards(Integer retards) { this.retards = retards; }
    public void setDiscipline(String discipline) { this.discipline = discipline; }
    public void setAppreciationGenerale(String appreciationGenerale) { this.appreciationGenerale = appreciationGenerale; }
    public void setDecision(String decision) { this.decision = decision; }
    public void setPdfData(byte[] pdfData) { this.pdfData = pdfData; }

    // Discipline (bloc « Discipline » du bulletin)
    @Column(name = "exclusion_jours")
    private Integer exclusionJours = 0;
    @Column(name = "consignes_heures")
    private Integer consignesHeures = 0;
    @Column(name = "avertissement_conduite")
    private Boolean avertissementConduite = false;
    @Column(name = "blame_conduite")
    private Boolean blameConduite = false;
    @Column(name = "exclusion_definitive")
    private Boolean exclusionDefinitive = false;

    public Integer getExclusionJours() { return exclusionJours; }
    public void setExclusionJours(Integer v) { this.exclusionJours = v; }
    public Integer getConsignesHeures() { return consignesHeures; }
    public void setConsignesHeures(Integer v) { this.consignesHeures = v; }
    public Boolean getAvertissementConduite() { return avertissementConduite; }
    public void setAvertissementConduite(Boolean v) { this.avertissementConduite = v; }
    public Boolean getBlameConduite() { return blameConduite; }
    public void setBlameConduite(Boolean v) { this.blameConduite = v; }
    public Boolean getExclusionDefinitive() { return exclusionDefinitive; }
    public void setExclusionDefinitive(Boolean v) { this.exclusionDefinitive = v; }
}
