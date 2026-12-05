package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.MatiereRequest;
import com.gestionnaire.gestion.dto.MatiereResponse;
import com.gestionnaire.gestion.entity.Matiere;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.AffectationMatiereRepository;
import com.gestionnaire.gestion.repository.MatiereRepository;
import com.gestionnaire.gestion.repository.NoteRepository;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/matieres")
public class MatiereController {

    private final MatiereRepository matiereRepository;
    private final NoteRepository noteRepository;
    private final AffectationMatiereRepository affectationRepository;

    public MatiereController(MatiereRepository matiereRepository, NoteRepository noteRepository,
                             AffectationMatiereRepository affectationRepository) {
        this.matiereRepository = matiereRepository;
        this.noteRepository = noteRepository;
        this.affectationRepository = affectationRepository;
    }

    @GetMapping
    public List<MatiereResponse> getAll() {
        return matiereRepository.findAll().stream()
                .sorted(Comparator.comparing(Matiere::getNom, String.CASE_INSENSITIVE_ORDER))
                .map(this::toResponse).toList();
    }

    @PostMapping
    public MatiereResponse create(@Valid @RequestBody MatiereRequest request) {
        verifierNomLibre(request.nom().trim(), null);
        Matiere matiere = new Matiere(request.nom().trim(), coefficient(request));
        return toResponse(matiereRepository.save(matiere));
    }

    @PutMapping("/{id}")
    public MatiereResponse update(@PathVariable Long id, @Valid @RequestBody MatiereRequest request) {
        Matiere matiere = trouver(id);
        verifierNomLibre(request.nom().trim(), id);
        matiere.setNom(request.nom().trim());
        matiere.setCoefficient(coefficient(request));
        return toResponse(matiereRepository.save(matiere));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        Matiere matiere = trouver(id);
        if (noteRepository.existsByMatiereId(id)) {
            throw Erreurs.conflit("Impossible de supprimer « " + matiere.getNom() + " » : des notes ont été saisies dans cette matière.");
        }
        if (affectationRepository.existsByMatiereId(id)) {
            throw Erreurs.conflit("Impossible de supprimer « " + matiere.getNom() + " » : elle est affectée à des classes. Retirez d'abord ces affectations.");
        }
        matiereRepository.delete(matiere);
    }

    private void verifierNomLibre(String nom, Long idActuel) {
        boolean pris = matiereRepository.findAll().stream()
                .anyMatch(m -> m.getNom().equalsIgnoreCase(nom) && !m.getId().equals(idActuel));
        if (pris) throw Erreurs.conflit("Une matière nommée « " + nom + " » existe déjà.");
    }

    private Integer coefficient(MatiereRequest request) {
        return request.coefficient() != null ? request.coefficient() : 1;
    }

    private Matiere trouver(Long id) {
        return matiereRepository.findById(id).orElseThrow(() -> Erreurs.introuvable("Matière introuvable."));
    }

    private MatiereResponse toResponse(Matiere m) {
        return new MatiereResponse(m.getId(), m.getNom(), m.getCoefficient());
    }
}