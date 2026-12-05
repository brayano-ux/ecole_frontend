package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.service.Niveaux;
import com.gestionnaire.gestion.dto.ClasseRequest;
import com.gestionnaire.gestion.dto.ClasseResponse;
import com.gestionnaire.gestion.dto.EleveResponse;
import com.gestionnaire.gestion.entity.Classe;
import com.gestionnaire.gestion.entity.Eleve;
import com.gestionnaire.gestion.entity.Enseignant;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.AffectationMatiereRepository;
import com.gestionnaire.gestion.repository.ClasseRepository;
import com.gestionnaire.gestion.repository.EnseignantRepository;
import com.gestionnaire.gestion.repository.InscriptionRepository;
import com.gestionnaire.gestion.service.AnneeService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/classes")
public class ClasseController {

    private final ClasseRepository classeRepository;
    private final InscriptionRepository inscriptionRepository;
    private final EnseignantRepository enseignantRepository;
    private final AffectationMatiereRepository affectationRepository;
    private final AnneeService anneeService;

    public ClasseController(ClasseRepository classeRepository, InscriptionRepository inscriptionRepository,
                            EnseignantRepository enseignantRepository, AffectationMatiereRepository affectationRepository,
                            AnneeService anneeService) {
        this.classeRepository = classeRepository;
        this.inscriptionRepository = inscriptionRepository;
        this.enseignantRepository = enseignantRepository;
        this.affectationRepository = affectationRepository;
        this.anneeService = anneeService;
    }

    @GetMapping
    public List<ClasseResponse> getAll() {
        return classeRepository.findAll().stream()
                .sorted(Comparator.comparing(Classe::getNom, String.CASE_INSENSITIVE_ORDER))
                .map(this::toResponse).toList();
    }

    @GetMapping("/{id}")
    public ClasseResponse getById(@PathVariable Long id) {
        return toResponse(trouver(id));
    }

    /** Élèves inscrits dans la classe pour une année (l'année courante par défaut). */
    @GetMapping("/{id}/eleves")
    public List<EleveResponse> getEleves(@PathVariable Long id, @RequestParam(required = false) String anneeScolaire) {
        String annee = anneeService.libelle(anneeScolaire);
        return inscriptionRepository.findByClasseIdAndAnneeScolaire(id, annee).stream()
                .map(i -> EleveController.toResponse(i.getEleve()))
                .sorted(Comparator.comparing(EleveResponse::nom, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(EleveResponse::prenom, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** Niveaux distincts (ex : 6ème, 5ème...), utilisés pour les frais de scolarité. */
    @GetMapping("/niveaux")
    public List<String> niveaux() {
        return classeRepository.findAll().stream().map(Classe::getNiveau).distinct()
                .sorted(java.util.Comparator.comparingInt((String n) -> {
                    int i = Niveaux.STANDARD.indexOf(n);
                    return i < 0 ? Integer.MAX_VALUE : i;
                }).thenComparing(java.util.Comparator.naturalOrder()))
                .toList();
    }


    @PostMapping
    public ClasseResponse create(@Valid @RequestBody ClasseRequest request) {
        Classe classe = new Classe(request.nom().trim(), Niveaux.normaliser(request.niveau()));
        classe.setProfesseurPrincipal(enseignant(request.professeurPrincipalId()));
        return toResponse(classeRepository.save(classe));
    }

    @PutMapping("/{id}")
    public ClasseResponse update(@PathVariable Long id, @Valid @RequestBody ClasseRequest request) {
        Classe classe = trouver(id);
        classe.setNom(request.nom().trim());
        classe.setNiveau(Niveaux.normaliser(request.niveau()));
        classe.setProfesseurPrincipal(enseignant(request.professeurPrincipalId()));
        return toResponse(classeRepository.save(classe));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        Classe classe = trouver(id);
        if (inscriptionRepository.existsByClasseId(id)) {
            throw Erreurs.conflit("Impossible de supprimer la classe « " + classe.getNom() + " » : des élèves y sont inscrits.");
        }
        if (affectationRepository.existsByClasseId(id)) {
            throw Erreurs.conflit("Impossible de supprimer la classe « " + classe.getNom() + " » : des matières lui sont affectées. Retirez-les d'abord.");
        }
        classeRepository.delete(classe);
    }

    private Enseignant enseignant(Long id) {
        if (id == null) return null;
        return enseignantRepository.findById(id).orElseThrow(() -> Erreurs.invalide("Professeur principal introuvable."));
    }

    private Classe trouver(Long id) {
        return classeRepository.findById(id).orElseThrow(() -> Erreurs.introuvable("Classe introuvable."));
    }

    private ClasseResponse toResponse(Classe c) {
        Enseignant pp = c.getProfesseurPrincipal();
        return new ClasseResponse(c.getId(), c.getNom(), c.getNiveau(),
                pp != null ? pp.getId() : null,
                pp != null ? pp.getPrenom() + " " + pp.getNom() : null);
    }
}