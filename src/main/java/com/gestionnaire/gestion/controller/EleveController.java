package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.EleveRequest;
import com.gestionnaire.gestion.dto.EleveResponse;
import com.gestionnaire.gestion.entity.Eleve;
import com.gestionnaire.gestion.entity.PhotoEleve;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.*;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/eleves")
public class EleveController {

    private final EleveRepository eleveRepository;
    private final NoteRepository noteRepository;
    private final PaiementRepository paiementRepository;
    private final InscriptionRepository inscriptionRepository;
    private final BulletinRepository bulletinRepository;
    private final AbsenceRepository absenceRepository;
    private final PhotoEleveRepository photoRepository;

    /** Taille maximale d'une photo (l'application la réduit avant l'envoi). */
    private static final int TAILLE_MAX_PHOTO = 1024 * 1024;

    public record PhotoDto(String image) {}

    public EleveController(EleveRepository eleveRepository, NoteRepository noteRepository,
                           PaiementRepository paiementRepository, InscriptionRepository inscriptionRepository,
                           BulletinRepository bulletinRepository, AbsenceRepository absenceRepository,
                           PhotoEleveRepository photoRepository) {
        this.photoRepository = photoRepository;
        this.eleveRepository = eleveRepository;
        this.noteRepository = noteRepository;
        this.paiementRepository = paiementRepository;
        this.inscriptionRepository = inscriptionRepository;
        this.bulletinRepository = bulletinRepository;
        this.absenceRepository = absenceRepository;
    }

    @GetMapping
    public List<EleveResponse> getAll() {
        Set<Long> avecPhoto = new HashSet<>(photoRepository.idsAvecPhoto());
        return eleveRepository.findAll().stream()
                .sorted(Comparator.comparing(Eleve::getNom, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Eleve::getPrenom, String.CASE_INSENSITIVE_ORDER))
                .map(e -> toResponse(e, avecPhoto.contains(e.getId()))).toList();
    }

    @GetMapping("/{id}")
    public EleveResponse getById(@PathVariable Long id) {
        return toResponse(trouver(id), photoRepository.existsById(id));
    }

    /** Photo de l'élève en data URL ({"image": null} s'il n'en a pas). */
    @GetMapping("/{id}/photo")
    public Map<String, String> getPhoto(@PathVariable Long id) {
        trouver(id);
        String image = photoRepository.findById(id).map(PhotoEleve::getImage).orElse(null);
        return java.util.Collections.singletonMap("image", image);
    }

    /** Enregistre ou remplace la photo (data URL JPEG ou PNG) ; une valeur vide la supprime. */
    @PutMapping("/{id}/photo")
    public EleveResponse enregistrerPhoto(@PathVariable Long id, @RequestBody PhotoDto d) {
        Eleve eleve = trouver(id);
        String image = d == null || d.image() == null || d.image().isBlank() ? null : d.image().trim();
        if (image == null) {
            photoRepository.deleteById(id);
            return toResponse(eleve, false);
        }
        if (!image.matches("^data:image/(png|jpeg|jpg);base64,[A-Za-z0-9+/=]+$")) {
            throw Erreurs.invalide("La photo doit être une image JPEG ou PNG.");
        }
        if (image.length() > TAILLE_MAX_PHOTO * 4 / 3) {
            throw Erreurs.invalide("La photo est trop lourde (1 Mo au maximum).");
        }
        PhotoEleve photo = photoRepository.findById(id).orElseGet(() -> new PhotoEleve(id, image));
        photo.setImage(image);
        photoRepository.save(photo);
        return toResponse(eleve, true);
    }

    @DeleteMapping("/{id}/photo")
    public EleveResponse supprimerPhoto(@PathVariable Long id) {
        Eleve eleve = trouver(id);
        if (photoRepository.existsById(id)) photoRepository.deleteById(id);
        return toResponse(eleve, false);
    }

    @PostMapping
    public EleveResponse create(@Valid @RequestBody EleveRequest request) {
        String matricule = matricule(request);
        verifierMatriculeLibre(matricule, null);
        Eleve eleve = new Eleve(
                request.nom().trim(), request.prenom().trim(), request.dateNaissance(),
                request.sexe(), request.nomParent(), request.telephoneParent(),
                matricule, request.lieuNaissance()
        );
        return toResponse(eleveRepository.save(eleve), false);
    }

    @PutMapping("/{id}")
    public EleveResponse update(@PathVariable Long id, @Valid @RequestBody EleveRequest request) {
        Eleve eleve = trouver(id);
        String matricule = matricule(request);
        verifierMatriculeLibre(matricule, id);
        eleve.setNom(request.nom().trim());
        eleve.setPrenom(request.prenom().trim());
        eleve.setDateNaissance(request.dateNaissance());
        eleve.setSexe(request.sexe());
        eleve.setNomParent(request.nomParent());
        eleve.setTelephoneParent(request.telephoneParent());
        eleve.setMatricule(matricule);
        eleve.setLieuNaissance(request.lieuNaissance());
        return toResponse(eleveRepository.save(eleve), photoRepository.existsById(id));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        Eleve eleve = trouver(id);
        List<String> liens = new ArrayList<>();
        if (inscriptionRepository.existsByEleveId(id)) liens.add("inscriptions");
        if (noteRepository.existsByEleveId(id)) liens.add("notes");
        if (paiementRepository.existsByEleveId(id)) liens.add("paiements");
        if (bulletinRepository.existsByEleveId(id)) liens.add("bulletins");
        if (absenceRepository.existsByEleveId(id)) liens.add("absences");
        if (!liens.isEmpty()) {
            throw Erreurs.conflit("Impossible de supprimer " + eleve.getPrenom() + " " + eleve.getNom()
                    + " : cet élève a des " + String.join(", ", liens) + ". Son historique doit être conservé.");
        }
        if (photoRepository.existsById(id)) photoRepository.deleteById(id);
        eleveRepository.delete(eleve);
    }

    private String matricule(EleveRequest request) {
        return request.matricule() == null || request.matricule().isBlank() ? null : request.matricule().trim();
    }

    private void verifierMatriculeLibre(String matricule, Long idActuel) {
        if (matricule == null) return;
        boolean pris = eleveRepository.findAll().stream()
                .anyMatch(e -> matricule.equalsIgnoreCase(e.getMatricule()) && !e.getId().equals(idActuel));
        if (pris) throw Erreurs.conflit("Le matricule " + matricule + " est déjà attribué à un autre élève.");
    }

    private Eleve trouver(Long id) {
        return eleveRepository.findById(id).orElseThrow(() -> Erreurs.introuvable("Élève introuvable."));
    }

    static EleveResponse toResponse(Eleve eleve) {
        return toResponse(eleve, null);
    }

    static EleveResponse toResponse(Eleve eleve, Boolean aPhoto) {
        return new EleveResponse(
                eleve.getId(), eleve.getNom(), eleve.getPrenom(),
                eleve.getDateNaissance(), eleve.getSexe(),
                eleve.getNomParent(), eleve.getTelephoneParent(),
                eleve.getMatricule(), eleve.getLieuNaissance(), aPhoto
        );
    }
}