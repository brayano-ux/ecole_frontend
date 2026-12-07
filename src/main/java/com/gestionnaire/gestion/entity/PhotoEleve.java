package com.gestionnaire.gestion.entity;

import jakarta.persistence.*;

/**
 * Photo d'identité d'un élève (data URL JPEG ou PNG), dans sa propre table
 * pour ne pas alourdir les listes d'élèves et les calculs de notes.
 */
@Entity
@Table(name = "photos_eleves")
public class PhotoEleve {

    @Id
    @Column(name = "eleve_id")
    private Long eleveId;

    @Lob
    @Column(name = "image", columnDefinition = "LONGTEXT", nullable = false)
    private String image;

    protected PhotoEleve() {}

    public PhotoEleve(Long eleveId, String image) {
        this.eleveId = eleveId;
        this.image = image;
    }

    public Long getEleveId() { return eleveId; }
    public String getImage() { return image; }
    public void setImage(String image) { this.image = image; }
}
