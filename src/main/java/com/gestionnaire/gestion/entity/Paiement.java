package com.gestionnaire.gestion.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "paiements")
public class Paiement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "eleve_id", nullable = false)
    private Eleve eleve;

    @Column(nullable = false)
    private Double montant;

    @Column(nullable = false)
    private String motif; // ex: "Frais de scolarité T1", "Cantine"

    @Column(name = "mode_paiement", nullable = false)
    private String modePaiement; // "Espèces", "Mobile Money", "Virement"

    @Column(name = "date_paiement", nullable = false)
    private LocalDate datePaiement;

    // Année scolaire à laquelle le paiement est rattaché (ex : "2026-2027")
    @Column(name = "annee_scolaire", length = 9)
    private String anneeScolaire;

    protected Paiement() {}


    public Paiement(Eleve eleve, Double montant, String motif, String modePaiement, LocalDate datePaiement) {
        this.eleve = eleve;
        this.montant = montant;
        this.motif = motif;
        this.modePaiement = modePaiement;
        this.datePaiement = datePaiement;
    }

    public Long getId() { return id; }
    public Eleve getEleve() { return eleve; }
    public Double getMontant() { return montant; }
    public String getMotif() { return motif; }
    public String getModePaiement() { return modePaiement; }
    public LocalDate getDatePaiement() { return datePaiement; }
    public String getAnneeScolaire() { return anneeScolaire; }
    public void setAnneeScolaire(String anneeScolaire) { this.anneeScolaire = anneeScolaire; }

    public void setEleve(Eleve eleve) { this.eleve = eleve; }
    public void setMontant(Double montant) { this.montant = montant; }
    public void setMotif(String motif) { this.motif = motif; }
    public void setModePaiement(String modePaiement) { this.modePaiement = modePaiement; }
    public void setDatePaiement(LocalDate datePaiement) { this.datePaiement = datePaiement; }
}