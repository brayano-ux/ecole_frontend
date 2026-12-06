package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.entity.Etablissement;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.EtablissementRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

/** Paramètres de l'établissement (lecture : tout compte ; modification : direction, voir SecurityConfig). */
@RestController
@RequestMapping("/api/etablissement")
public class EtablissementController {

    private static final int TAILLE_MAX_IMAGE = 3 * 1024 * 1024;

    private final EtablissementRepository repository;

    public EtablissementController(EtablissementRepository repository) {
        this.repository = repository;
    }

    public record EtablissementDto(
            @NotBlank(message = "Le nom de l'établissement est obligatoire.") String nomFr,
            String nomEn,
            String delegationRegionaleFr, String delegationRegionaleEn,
            String delegationDepartementaleFr, String delegationDepartementaleEn,
            String ville, String telephone, String boitePostale,
            String chefNom, String chefTitre,
            @NotNull @DecimalMin("0") @DecimalMax("20") Double seuilTableauHonneur,
            @NotNull @DecimalMin("0") @DecimalMax("20") Double seuilEncouragement,
            @NotNull @DecimalMin("0") @DecimalMax("20") Double seuilFelicitations,
            @NotNull @DecimalMin("0") @DecimalMax("20") Double seuilAvertissement,
            @NotNull @DecimalMin("0") @DecimalMax("20") Double seuilBlame,
            String logo, String cachet
    ) {}

    public record ImageDto(String image) {}

    @GetMapping
    public EtablissementDto lire() {
        return toDto(courant());
    }

    @PutMapping
    public EtablissementDto modifier(@Valid @RequestBody EtablissementDto d) {
        if (!(d.seuilTableauHonneur() <= d.seuilEncouragement() && d.seuilEncouragement() <= d.seuilFelicitations())) {
            throw Erreurs.invalide("Les seuils doivent croître : tableau d'honneur ≤ encouragements ≤ félicitations.");
        }
        if (d.seuilBlame() > d.seuilAvertissement()) {
            throw Erreurs.invalide("Le seuil du blâme doit être inférieur ou égal à celui de l'avertissement.");
        }
        Etablissement e = courant();
        e.setNomFr(d.nomFr().trim());
        e.setNomEn(texte(d.nomEn()));
        e.setDelegationRegionaleFr(texte(d.delegationRegionaleFr()));
        e.setDelegationRegionaleEn(texte(d.delegationRegionaleEn()));
        e.setDelegationDepartementaleFr(texte(d.delegationDepartementaleFr()));
        e.setDelegationDepartementaleEn(texte(d.delegationDepartementaleEn()));
        e.setVille(texte(d.ville()));
        e.setTelephone(texte(d.telephone()));
        e.setBoitePostale(texte(d.boitePostale()));
        e.setChefNom(texte(d.chefNom()));
        e.setChefTitre(texte(d.chefTitre()));
        e.setSeuilTableauHonneur(d.seuilTableauHonneur());
        e.setSeuilEncouragement(d.seuilEncouragement());
        e.setSeuilFelicitations(d.seuilFelicitations());
        e.setSeuilAvertissement(d.seuilAvertissement());
        e.setSeuilBlame(d.seuilBlame());
        return toDto(repository.save(e));
    }

    /** Logo ou cachet en data URL ; une valeur vide revient à l'image fournie avec l'application. */
    @PutMapping("/{type}")
    public EtablissementDto image(@PathVariable String type, @RequestBody ImageDto d) {
        String image = d.image() == null || d.image().isBlank() ? null : d.image().trim();
        if (image != null) {
            if (!image.matches("^data:image/(png|jpeg|jpg);base64,[A-Za-z0-9+/=]+$")) {
                throw Erreurs.invalide("Image invalide : choisissez un fichier PNG ou JPEG.");
            }
            if (image.length() > TAILLE_MAX_IMAGE * 4 / 3) {
                throw Erreurs.invalide("Image trop lourde (3 Mo maximum).");
            }
        }
        Etablissement e = courant();
        switch (type) {
            case "logo" -> e.setLogo(image);
            case "cachet" -> e.setCachet(image);
            default -> throw Erreurs.introuvable("Image inconnue.");
        }
        return toDto(repository.save(e));
    }

    private Etablissement courant() {
        return repository.findById(1L).orElseGet(() -> repository.save(new Etablissement()));
    }

    private static String texte(String v) {
        return v == null ? "" : v.trim();
    }

    private static EtablissementDto toDto(Etablissement e) {
        return new EtablissementDto(e.getNomFr(), e.getNomEn(),
                e.getDelegationRegionaleFr(), e.getDelegationRegionaleEn(),
                e.getDelegationDepartementaleFr(), e.getDelegationDepartementaleEn(),
                e.getVille(), e.getTelephone(), e.getBoitePostale(), e.getChefNom(), e.getChefTitre(),
                e.getSeuilTableauHonneur(), e.getSeuilEncouragement(), e.getSeuilFelicitations(),
                e.getSeuilAvertissement(), e.getSeuilBlame(), e.getLogo(), e.getCachet());
    }
}
