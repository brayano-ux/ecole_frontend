package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.InscriptionLotRequest;
import com.gestionnaire.gestion.dto.InscriptionRequest;
import com.gestionnaire.gestion.dto.InscriptionResponse;
import com.gestionnaire.gestion.entity.Classe;
import com.gestionnaire.gestion.entity.Eleve;
import com.gestionnaire.gestion.entity.Inscription;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.ClasseRepository;
import com.gestionnaire.gestion.repository.EleveRepository;
import com.gestionnaire.gestion.repository.InscriptionRepository;
import com.gestionnaire.gestion.service.AnneeService;
import jakarta.validation.Valid;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/inscriptions")
public class InscriptionController {

    private final InscriptionRepository inscriptionRepository;
    private final EleveRepository eleveRepository;
    private final ClasseRepository classeRepository;
    private final AnneeService anneeService;

    public InscriptionController(InscriptionRepository inscriptionRepository, EleveRepository eleveRepository,
                                 ClasseRepository classeRepository, AnneeService anneeService) {
        this.inscriptionRepository = inscriptionRepository;
        this.eleveRepository = eleveRepository;
        this.classeRepository = classeRepository;
        this.anneeService = anneeService;
    }

    /** Inscriptions d'une année (toutes années si "toutes=true"). */
    @GetMapping
    public List<InscriptionResponse> getAll(@RequestParam(required = false) String anneeScolaire,
                                            @RequestParam(defaultValue = "false") boolean toutes) {
        List<Inscription> liste = toutes
                ? inscriptionRepository.findAll()
                : inscriptionRepository.findByAnneeScolaire(anneeService.libelle(anneeScolaire));
        return liste.stream()
                .sorted(Comparator.comparing(Inscription::getAnneeScolaire).reversed()
                        .thenComparing(i -> i.getClasse().getNom())
                        .thenComparing(i -> i.getEleve().getNom()))
                .map(this::toResponse).toList();
    }

    @PostMapping
    public InscriptionResponse create(@Valid @RequestBody InscriptionRequest request) {
        String annee = anneeService.libelle(request.anneeScolaire());
        Eleve eleve = eleve(request.eleveId());
        Classe classe = classe(request.classeId());
        verifierNonInscrit(eleve, annee, null);
        Inscription inscription = new Inscription(
                eleve, classe, annee,
                request.dateInscription() != null ? request.dateInscription() : LocalDate.now(),
                Boolean.TRUE.equals(request.redoublant())
        );
        return toResponse(inscriptionRepository.save(inscription));
    }

    /** Changement de classe ou de statut redoublant. */
    @PutMapping("/{id}")
    public InscriptionResponse update(@PathVariable Long id, @Valid @RequestBody InscriptionRequest request) {
        Inscription inscription = trouver(id);
        String annee = anneeService.libelle(request.anneeScolaire() != null ? request.anneeScolaire() : inscription.getAnneeScolaire());
        Eleve eleve = eleve(request.eleveId());
        verifierNonInscrit(eleve, annee, id);
        inscription.setEleve(eleve);
        inscription.setClasse(classe(request.classeId()));
        inscription.setAnneeScolaire(annee);
        if (request.dateInscription() != null) inscription.setDateInscription(request.dateInscription());
        inscription.setRedoublant(Boolean.TRUE.equals(request.redoublant()));
        return toResponse(inscriptionRepository.save(inscription));
    }

    /** Réinscription groupée (passage à l'année suivante). Les élèves déjà inscrits sont ignorés. */
    @PostMapping("/lot")
    @Transactional
    public List<InscriptionResponse> lot(@Valid @RequestBody InscriptionLotRequest request) {
        String annee = anneeService.libelle(request.anneeScolaire());
        Classe classe = classe(request.classeId());
        List<InscriptionResponse> creees = new ArrayList<>();
        for (InscriptionLotRequest.Ligne ligne : request.eleves()) {
            Eleve eleve = eleve(ligne.eleveId());
            if (inscriptionRepository.findByEleveIdAndAnneeScolaire(eleve.getId(), annee).isPresent()) continue;
            Inscription i = new Inscription(eleve, classe, annee, LocalDate.now(), Boolean.TRUE.equals(ligne.redoublant()));
            creees.add(toResponse(inscriptionRepository.save(i)));
        }
        return creees;
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        inscriptionRepository.delete(trouver(id));
    }

    private void verifierNonInscrit(Eleve eleve, String annee, Long idActuel) {
        inscriptionRepository.findByEleveIdAndAnneeScolaire(eleve.getId(), annee)
                .filter(i -> !i.getId().equals(idActuel))
                .ifPresent(i -> {
                    throw Erreurs.conflit(eleve.getPrenom() + " " + eleve.getNom() + " est déjà inscrit(e) en "
                            + i.getClasse().getNom() + " pour " + annee + ".");
                });
    }

    private Eleve eleve(Long id) {
        return eleveRepository.findById(id).orElseThrow(() -> Erreurs.invalide("Élève introuvable."));
    }

    private Classe classe(Long id) {
        return classeRepository.findById(id).orElseThrow(() -> Erreurs.invalide("Classe introuvable."));
    }

    private Inscription trouver(Long id) {
        return inscriptionRepository.findById(id).orElseThrow(() -> Erreurs.introuvable("Inscription introuvable."));
    }

    private InscriptionResponse toResponse(Inscription i) {
        return new InscriptionResponse(
                i.getId(), i.getEleve().getId(),
                i.getEleve().getPrenom() + " " + i.getEleve().getNom(),
                i.getClasse().getId(), i.getClasse().getNom(),
                i.getAnneeScolaire(), i.getDateInscription(), i.getRedoublant()
        );
    }
}