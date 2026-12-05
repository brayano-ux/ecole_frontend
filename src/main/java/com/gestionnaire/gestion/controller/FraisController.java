package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.FraisDtos.*;
import com.gestionnaire.gestion.entity.FraisScolarite;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.FraisScolariteRepository;
import com.gestionnaire.gestion.service.AnneeService;
import com.gestionnaire.gestion.service.FraisService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;

/** Frais de scolarité par niveau et suivi des paiements par élève. */
@RestController
@RequestMapping("/api/frais")
public class FraisController {

    private final FraisScolariteRepository fraisRepository;
    private final FraisService fraisService;
    private final AnneeService anneeService;

    public FraisController(FraisScolariteRepository fraisRepository, FraisService fraisService, AnneeService anneeService) {
        this.fraisRepository = fraisRepository;
        this.fraisService = fraisService;
        this.anneeService = anneeService;
    }

    @GetMapping
    public List<FraisResponse> liste(@RequestParam(required = false) String anneeScolaire) {
        return fraisRepository.findByAnneeScolaire(anneeService.libelle(anneeScolaire)).stream()
                .sorted(Comparator.comparing(FraisScolarite::getNiveau))
                .map(this::toResponse).toList();
    }

    /** Crée ou met à jour le montant d'un niveau pour l'année. */
    @PutMapping
    public FraisResponse definir(@Valid @RequestBody FraisRequest request) {
        String annee = anneeService.libelle(request.anneeScolaire());
        String niveau = com.gestionnaire.gestion.service.Niveaux.normaliser(request.niveau());
        FraisScolarite frais = fraisRepository.findByAnneeScolaireAndNiveau(annee, niveau)
                .orElseGet(() -> new FraisScolarite(annee, niveau, request.montant()));
        frais.setMontant(request.montant());
        return toResponse(fraisRepository.save(frais));
    }

    @DeleteMapping("/{id}")
    public void supprimer(@PathVariable Long id) {
        fraisRepository.delete(fraisRepository.findById(id).orElseThrow(() -> Erreurs.introuvable("Tarif introuvable.")));
    }

    @GetMapping("/situation")
    public List<SituationEleve> situation(@RequestParam(required = false) String anneeScolaire) {
        return fraisService.situation(anneeService.resoudre(anneeScolaire));
    }

    private FraisResponse toResponse(FraisScolarite f) {
        return new FraisResponse(f.getId(), f.getAnneeScolaire(), f.getNiveau(), f.getMontant());
    }
}
