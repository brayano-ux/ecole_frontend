package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.AffectationMatiereRequest;
import com.gestionnaire.gestion.dto.AffectationMatiereResponse;
import com.gestionnaire.gestion.entity.AffectationMatiere;
import com.gestionnaire.gestion.entity.Classe;
import com.gestionnaire.gestion.entity.Enseignant;
import com.gestionnaire.gestion.entity.Matiere;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.AffectationMatiereRepository;
import com.gestionnaire.gestion.repository.ClasseRepository;
import com.gestionnaire.gestion.repository.EnseignantRepository;
import com.gestionnaire.gestion.repository.MatiereRepository;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;

/** Matières d'une classe : coefficient et enseignant responsable. */
@RestController
@RequestMapping("/api/affectations")
public class AffectationMatiereController {

    private final AffectationMatiereRepository affectationRepository;
    private final ClasseRepository classeRepository;
    private final MatiereRepository matiereRepository;
    private final EnseignantRepository enseignantRepository;

    public AffectationMatiereController(AffectationMatiereRepository affectationRepository, ClasseRepository classeRepository,
                                        MatiereRepository matiereRepository, EnseignantRepository enseignantRepository) {
        this.affectationRepository = affectationRepository;
        this.classeRepository = classeRepository;
        this.matiereRepository = matiereRepository;
        this.enseignantRepository = enseignantRepository;
    }

    @GetMapping
    public List<AffectationMatiereResponse> getByClasse(@RequestParam Long classeId) {
        return affectationRepository.findByClasseId(classeId).stream()
                .sorted(Comparator.comparing(a -> a.getMatiere().getNom(), String.CASE_INSENSITIVE_ORDER))
                .map(AffectationMatiereController::toResponse)
                .toList();
    }

    @PostMapping
    public AffectationMatiereResponse create(@Valid @RequestBody AffectationMatiereRequest request) {
        Classe classe = classeRepository.findById(request.classeId())
                .orElseThrow(() -> Erreurs.invalide("Classe introuvable."));
        Matiere matiere = matiereRepository.findById(request.matiereId())
                .orElseThrow(() -> Erreurs.invalide("Matière introuvable."));
        if (affectationRepository.findByClasseIdAndMatiereId(classe.getId(), matiere.getId()).isPresent()) {
            throw Erreurs.conflit("« " + matiere.getNom() + " » est déjà affectée à " + classe.getNom() + ". Modifiez l'affectation existante.");
        }
        AffectationMatiere affectation = new AffectationMatiere(classe, matiere, request.coefficient());
        affectation.setEnseignant(enseignant(request.enseignantId()));
        affectation.setCompetence(competence(request.competence()));
        return toResponse(affectationRepository.save(affectation));
    }

    /** Modifie le coefficient et/ou l'enseignant d'une affectation. */
    @PutMapping("/{id}")
    public AffectationMatiereResponse update(@PathVariable Long id, @Valid @RequestBody AffectationMatiereRequest request) {
        AffectationMatiere affectation = affectationRepository.findById(id)
                .orElseThrow(() -> Erreurs.introuvable("Affectation introuvable."));
        affectation.setCoefficient(request.coefficient());
        affectation.setEnseignant(enseignant(request.enseignantId()));
        if (request.competence() != null) affectation.setCompetence(competence(request.competence()));
        return toResponse(affectationRepository.save(affectation));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        AffectationMatiere affectation = affectationRepository.findById(id)
                .orElseThrow(() -> Erreurs.introuvable("Affectation introuvable."));
        affectationRepository.delete(affectation);
    }

    static String competence(String texte) {
        return texte == null || texte.isBlank() ? null : texte.trim();
    }

    private Enseignant enseignant(Long id) {
        if (id == null) return null;
        return enseignantRepository.findById(id).orElseThrow(() -> Erreurs.invalide("Enseignant introuvable."));
    }

    static AffectationMatiereResponse toResponse(AffectationMatiere a) {
        Enseignant e = a.getEnseignant();
        return new AffectationMatiereResponse(
                a.getId(), a.getClasse().getId(), a.getClasse().getNom(),
                a.getMatiere().getId(), a.getMatiere().getNom(), a.getCoefficient(),
                e != null ? e.getId() : null, e != null ? e.getPrenom() + " " + e.getNom() : null,
                a.getCompetence()
        );
    }
}