package com.gestionnaire.gestion.entity;

import jakarta.persistence.*;

/**
 * Identité de l'établissement (en-tête bilingue des bulletins, signature, cachet)
 * et seuils des mérites. Une seule ligne en base.
 */
@Entity
@Table(name = "etablissement")
public class Etablissement {

    @Id
    private Long id = 1L;

    @Column(name = "nom_fr")
    private String nomFr = "INSTITUT POLYVALENT BILINGUE MOTHER ROSA";
    @Column(name = "nom_en")
    private String nomEn = "MOTHER ROSA BILINGUAL POLYVALENT INSTITUTE";
    @Column(name = "delegation_regionale_fr")
    private String delegationRegionaleFr = "";
    @Column(name = "delegation_regionale_en")
    private String delegationRegionaleEn = "";
    @Column(name = "delegation_departementale_fr")
    private String delegationDepartementaleFr = "";
    @Column(name = "delegation_departementale_en")
    private String delegationDepartementaleEn = "";
    private String ville = "";
    private String telephone = "653 238 113 / 657 703 796";
    @Column(name = "boite_postale")
    private String boitePostale = "";
    @Column(name = "chef_nom")
    private String chefNom = "";
    @Column(name = "chef_titre")
    private String chefTitre = "Le Principal";

    // Mérites (moyenne du bulletin)
    @Column(name = "seuil_tableau_honneur")
    private Double seuilTableauHonneur = 12.0;
    @Column(name = "seuil_encouragement")
    private Double seuilEncouragement = 14.0;
    @Column(name = "seuil_felicitations")
    private Double seuilFelicitations = 16.0;
    /** Avertissement travail si la moyenne est strictement inférieure */
    @Column(name = "seuil_avertissement")
    private Double seuilAvertissement = 8.0;
    /** Blâme travail si la moyenne est strictement inférieure */
    @Column(name = "seuil_blame")
    private Double seuilBlame = 6.0;

    /** Images en data URL (data:image/png;base64,...) ; vides = images fournies avec l'application */
    @Lob
    @Column(name = "logo", columnDefinition = "LONGTEXT")
    private String logo;
    @Lob
    @Column(name = "cachet", columnDefinition = "LONGTEXT")
    private String cachet;

    public Etablissement() {}

    public Long getId() { return id; }
    public String getNomFr() { return nomFr; }
    public void setNomFr(String v) { this.nomFr = v; }
    public String getNomEn() { return nomEn; }
    public void setNomEn(String v) { this.nomEn = v; }
    public String getDelegationRegionaleFr() { return delegationRegionaleFr; }
    public void setDelegationRegionaleFr(String v) { this.delegationRegionaleFr = v; }
    public String getDelegationRegionaleEn() { return delegationRegionaleEn; }
    public void setDelegationRegionaleEn(String v) { this.delegationRegionaleEn = v; }
    public String getDelegationDepartementaleFr() { return delegationDepartementaleFr; }
    public void setDelegationDepartementaleFr(String v) { this.delegationDepartementaleFr = v; }
    public String getDelegationDepartementaleEn() { return delegationDepartementaleEn; }
    public void setDelegationDepartementaleEn(String v) { this.delegationDepartementaleEn = v; }
    public String getVille() { return ville; }
    public void setVille(String v) { this.ville = v; }
    public String getTelephone() { return telephone; }
    public void setTelephone(String v) { this.telephone = v; }
    public String getBoitePostale() { return boitePostale; }
    public void setBoitePostale(String v) { this.boitePostale = v; }
    public String getChefNom() { return chefNom; }
    public void setChefNom(String v) { this.chefNom = v; }
    public String getChefTitre() { return chefTitre; }
    public void setChefTitre(String v) { this.chefTitre = v; }
    public Double getSeuilTableauHonneur() { return seuilTableauHonneur; }
    public void setSeuilTableauHonneur(Double v) { this.seuilTableauHonneur = v; }
    public Double getSeuilEncouragement() { return seuilEncouragement; }
    public void setSeuilEncouragement(Double v) { this.seuilEncouragement = v; }
    public Double getSeuilFelicitations() { return seuilFelicitations; }
    public void setSeuilFelicitations(Double v) { this.seuilFelicitations = v; }
    public Double getSeuilAvertissement() { return seuilAvertissement; }
    public void setSeuilAvertissement(Double v) { this.seuilAvertissement = v; }
    public Double getSeuilBlame() { return seuilBlame; }
    public void setSeuilBlame(Double v) { this.seuilBlame = v; }
    public String getLogo() { return logo; }
    public void setLogo(String v) { this.logo = v; }
    public String getCachet() { return cachet; }
    public void setCachet(String v) { this.cachet = v; }
}
