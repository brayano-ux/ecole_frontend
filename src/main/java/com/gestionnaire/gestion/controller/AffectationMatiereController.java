package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.AffectationMatiereRequest;
import com.gestionnaire.gestion.dto.AffectationMatiereResponse;
import com.gestionnaire.gestion.entity.AffectationMatiere;
import com.gestionnaire.gestion.entity.Classe;
import com.gestionnaire.gestion.entity.Matiere;
import com.gestionnaire.gestion.repository.AffectationMatiereRepository;
import com.gestionnaire.gestion.repository.ClasseRepository;
import com.gestionnaire.gestion.repository.MatiereRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/affectations")
public class AffectationMatiereController {

    private final AffectationMatiereRepository affectationRepository;
    private final ClasseRepository classeRepository;
    private final MatiereRepository matiereRepository;

    public AffectationMatiereController(
            AffectationMatiereRepository affectationRepository,
            ClasseRepository classeRepository,
            MatiereRepository matiereRepository
    ) {
        this.affectationRepository = affectationRepository;
        this.classeRepository = classeRepository;
        this.matiereRepository = matiereRepository;
    }

    @GetMapping
    public List<AffectationMatiereResponse> getByClasse(@RequestParam Long classeId) {
        return affectationRepository.findByClasseId(classeId).stream()
                .map(this::toResponse)
                .toList();
    }

    @PostMapping
    public AffectationMatiereResponse create(@RequestBody AffectationMatiereRequest request) {
        Classe classe = classeRepository.findById(request.classeId())
                .orElseThrow(() -> new RuntimeException("Classe introuvable"));
        Matiere matiere = matiereRepository.findById(request.matiereId())
                .orElseThrow(() -> new RuntimeException("Matière introuvable"));

        AffectationMatiere affectation = new AffectationMatiere(classe, matiere, request.coefficient());
        return toResponse(affectationRepository.save(affectation));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        affectationRepository.deleteById(id);
    }

    private AffectationMatiereResponse toResponse(AffectationMatiere a) {
        return new AffectationMatiereResponse(
                a.getId(), a.getClasse().getId(), a.getClasse().getNom(),
                a.getMatiere().getId(), a.getMatiere().getNom(), a.getCoefficient()
        );
    }
}