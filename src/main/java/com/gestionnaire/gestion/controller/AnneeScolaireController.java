package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.AnneeDtos.AnneeRequest;
import com.gestionnaire.gestion.dto.AnneeDtos.AnneeResponse;
import com.gestionnaire.gestion.entity.AnneeScolaire;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.AnneeScolaireRepository;
import com.gestionnaire.gestion.repository.InscriptionRepository;
import com.gestionnaire.gestion.service.AnneeService;
import jakarta.validation.Valid;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/annees")
public class AnneeScolaireController {

    private final AnneeScolaireRepository repository;
    private final AnneeService anneeService;
    private final InscriptionRepository inscriptionRepository;

    public AnneeScolaireController(AnneeScolaireRepository repository, AnneeService anneeService,
                                   InscriptionRepository inscriptionRepository) {
        this.repository = repository;
        this.anneeService = anneeService;
        this.inscriptionRepository = inscriptionRepository;
    }

    @GetMapping
    public List<AnneeResponse> liste() {
        anneeService.courante(); // garantit qu'il en existe au moins une
        return repository.findAllByOrderByLibelleDesc().stream().map(this::toResponse).toList();
    }

    @GetMapping("/courante")
    public AnneeResponse courante() {
        return toResponse(anneeService.courante());
    }

    @PostMapping
    public AnneeResponse creer(@Valid @RequestBody AnneeRequest request) {
        AnneeService.verifierFormat(request.libelle());
        String libelle = request.libelle().trim();
        if (repository.findByLibelle(libelle).isPresent()) {
            throw Erreurs.conflit("L'année " + libelle + " existe déjà.");
        }
        AnneeScolaire annee = AnneeScolaire.parDefaut(libelle);
        appliquerDates(annee, request);
        return toResponse(repository.save(annee));
    }

    @PutMapping("/{id}")
    public AnneeResponse modifier(@PathVariable Long id, @Valid @RequestBody AnneeRequest request) {
        AnneeScolaire annee = trouver(id);
        if (!annee.getLibelle().equals(request.libelle().trim())) {
            throw Erreurs.invalide("Le libellé d'une année ne peut pas être modifié (il est utilisé par les inscriptions et les notes).");
        }
        appliquerDates(annee, request);
        return toResponse(repository.save(annee));
    }

    /** Fait de cette année l'année courante (utilisée par défaut partout dans l'application). */
    @PutMapping("/{id}/activer")
    @Transactional
    public AnneeResponse activer(@PathVariable Long id) {
        AnneeScolaire cible = trouver(id);
        repository.findAll().forEach(a -> a.setCourante(a.getId().equals(cible.getId())));
        return toResponse(cible);
    }

    /** Passage à l'année suivante : crée l'année N+1 si besoin et la rend courante. */
    @PostMapping("/passage")
    @Transactional
    public AnneeResponse passage() {
        AnneeScolaire actuelle = anneeService.courante();
        String libelleSuivant = AnneeService.suivante(actuelle.getLibelle());
        AnneeScolaire suivante = repository.findByLibelle(libelleSuivant)
                .orElseGet(() -> repository.save(AnneeScolaire.parDefaut(libelleSuivant)));
        repository.findAll().forEach(a -> a.setCourante(a.getId().equals(suivante.getId())));
        return toResponse(suivante);
    }

    @DeleteMapping("/{id}")
    public void supprimer(@PathVariable Long id) {
        AnneeScolaire annee = trouver(id);
        if (Boolean.TRUE.equals(annee.getCourante())) {
            throw Erreurs.conflit("Impossible de supprimer l'année courante.");
        }
        if (!inscriptionRepository.findByAnneeScolaire(annee.getLibelle()).isEmpty()) {
            throw Erreurs.conflit("Impossible de supprimer une année qui contient des inscriptions.");
        }
        repository.delete(annee);
    }

    private void appliquerDates(AnneeScolaire annee, AnneeRequest r) {
        if (!(r.dateDebut().isBefore(r.finTrimestre1()) && r.finTrimestre1().isBefore(r.finTrimestre2())
                && r.finTrimestre2().isBefore(r.dateFin()))) {
            throw Erreurs.invalide("Les dates doivent se suivre : début < fin T1 < fin T2 < fin d'année.");
        }
        annee.setDateDebut(r.dateDebut());
        annee.setFinTrimestre1(r.finTrimestre1());
        annee.setFinTrimestre2(r.finTrimestre2());
        annee.setDateFin(r.dateFin());
    }

    private AnneeScolaire trouver(Long id) {
        return repository.findById(id).orElseThrow(() -> Erreurs.introuvable("Année scolaire introuvable."));
    }

    private AnneeResponse toResponse(AnneeScolaire a) {
        return new AnneeResponse(a.getId(), a.getLibelle(), a.getDateDebut(), a.getFinTrimestre1(),
                a.getFinTrimestre2(), a.getDateFin(), a.getCourante());
    }
}
