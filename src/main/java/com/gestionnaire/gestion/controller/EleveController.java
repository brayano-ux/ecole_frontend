package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.EleveRequest;
import com.gestionnaire.gestion.dto.EleveResponse;
import com.gestionnaire.gestion.entity.Eleve;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.*;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/eleves")
public class EleveController {

    private final EleveRepository eleveRepository;
    private final NoteRepository noteRepository;
    private final PaiementRepository paiementRepository;
    private final InscriptionRepository inscriptionRepository;
    private final BulletinRepository bulletinRepository;
    private final AbsenceRepository absenceRepository;

    public EleveController(EleveRepository eleveRepository, NoteRepository noteRepository,
                           PaiementRepository paiementRepository, InscriptionRepository inscriptionRepository,
                           BulletinRepository bulletinRepository, AbsenceRepository absenceRepository) {
        this.eleveRepository = eleveRepository;
        this.noteRepository = noteRepository;
        this.paiementRepository = paiementRepository;
        this.inscriptionRepository = inscriptionRepository;
        this.bulletinRepository = bulletinRepository;
        this.absenceRepository = absenceRepository;
    }

    @GetMapping
    public List<EleveResponse> getAll() {
        return eleveRepository.findAll().stream()
                .sorted(Comparator.comparing(Eleve::getNom, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Eleve::getPrenom, String.CASE_INSENSITIVE_ORDER))
                .map(EleveController::toResponse).toList();
    }

    @GetMapping("/{id}")
    public EleveResponse getById(@PathVariable Long id) {
        return toResponse(trouver(id));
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
        return toResponse(eleveRepository.save(eleve));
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
        return toResponse(eleveRepository.save(eleve));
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
        return new EleveResponse(
                eleve.getId(), eleve.getNom(), eleve.getPrenom(),
                eleve.getDateNaissance(), eleve.getSexe(),
                eleve.getNomParent(), eleve.getTelephoneParent(),
                eleve.getMatricule(), eleve.getLieuNaissance()
        );
    }
}