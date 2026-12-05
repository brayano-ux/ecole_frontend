package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.AbsenceDtos.*;
import com.gestionnaire.gestion.entity.Absence;
import com.gestionnaire.gestion.entity.AnneeScolaire;
import com.gestionnaire.gestion.entity.Inscription;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.AbsenceRepository;
import com.gestionnaire.gestion.repository.AnneeScolaireRepository;
import com.gestionnaire.gestion.repository.InscriptionRepository;
import com.gestionnaire.gestion.security.AccesEnseignant;
import com.gestionnaire.gestion.service.AnneeService;
import jakarta.validation.Valid;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Absences saisies au fil de l'année (appel par classe et par jour). */
@RestController
@RequestMapping("/api/absences")
public class AbsenceController {

    private final AbsenceRepository absenceRepository;
    private final InscriptionRepository inscriptionRepository;
    private final AnneeScolaireRepository anneeRepository;
    private final AnneeService anneeService;
    private final AccesEnseignant accesEnseignant;

    public AbsenceController(AbsenceRepository absenceRepository, InscriptionRepository inscriptionRepository,
                             AnneeScolaireRepository anneeRepository, AnneeService anneeService,
                             AccesEnseignant accesEnseignant) {
        this.accesEnseignant = accesEnseignant;
        this.absenceRepository = absenceRepository;
        this.inscriptionRepository = inscriptionRepository;
        this.anneeRepository = anneeRepository;
        this.anneeService = anneeService;
    }

    /** Absences de l'année (courante par défaut), filtrables par classe, élève et période. */
    @GetMapping
    public List<AbsenceResponse> liste(@RequestParam(required = false) String anneeScolaire,
                                       @RequestParam(required = false) Long classeId,
                                       @RequestParam(required = false) Long eleveId,
                                       @RequestParam(required = false) LocalDate du,
                                       @RequestParam(required = false) LocalDate au) {
        String annee = anneeService.libelle(anneeScolaire);
        Map<Long, Inscription> inscriptions = inscriptionsParEleve(annee);
        Set<Long> classesAutorisees = accesEnseignant.classesAutorisees();
        return absenceRepository.findByAnneeScolaire(annee).stream()
                .filter(a -> eleveId == null || eleveId.equals(a.getEleve().getId()))
                .filter(a -> classesAutorisees == null || (inscriptions.containsKey(a.getEleve().getId())
                        && classesAutorisees.contains(inscriptions.get(a.getEleve().getId()).getClasse().getId())))
                .filter(a -> classeId == null || (inscriptions.containsKey(a.getEleve().getId())
                        && classeId.equals(inscriptions.get(a.getEleve().getId()).getClasse().getId())))
                .filter(a -> du == null || !a.getDate().isBefore(du))
                .filter(a -> au == null || !a.getDate().isAfter(au))
                .sorted(Comparator.comparing(Absence::getDate).reversed()
                        .thenComparing(a -> a.getEleve().getNom()))
                .map(a -> toResponse(a, inscriptions.get(a.getEleve().getId())))
                .toList();
    }

    /** Feuille d'appel : tous les élèves de la classe, avec l'absence déjà saisie ce jour-là. */
    @GetMapping("/appel")
    public List<LigneAppel> feuilleAppel(@RequestParam Long classeId, @RequestParam LocalDate date) {
        accesEnseignant.verifierClasse(classeId);
        String annee = anneeDe(date).getLibelle();
        return inscriptionRepository.findByClasseIdAndAnneeScolaire(classeId, annee).stream()
                .map(Inscription::getEleve)
                .sorted(Comparator.comparing((com.gestionnaire.gestion.entity.Eleve e) -> e.getNom()).thenComparing(e -> e.getPrenom()))
                .map(e -> absenceRepository.findByEleveIdAndDate(e.getId(), date)
                        .map(a -> new LigneAppel(e.getId(), e.getPrenom() + " " + e.getNom(), true, a.getHeures(), a.getJustifiee(), a.getMotif()))
                        .orElse(new LigneAppel(e.getId(), e.getPrenom() + " " + e.getNom(), false, null, null, null)))
                .toList();
    }

    /** Enregistre l'appel : les absents listés sont créés ou mis à jour, les autres élèves de la classe sont marqués présents. */
    @PostMapping("/appel")
    @Transactional
    public List<LigneAppel> enregistrerAppel(@Valid @RequestBody AppelRequest request) {
        accesEnseignant.verifierClasse(request.classeId());
        AnneeScolaire annee = anneeDe(request.date());
        if (request.date().isAfter(LocalDate.now())) {
            throw Erreurs.invalide("Impossible de saisir des absences pour une date future.");
        }
        List<Inscription> inscrits = inscriptionRepository.findByClasseIdAndAnneeScolaire(request.classeId(), annee.getLibelle());
        Map<Long, Inscription> parEleve = inscrits.stream()
                .collect(Collectors.toMap(i -> i.getEleve().getId(), Function.identity(), (a, b) -> a));
        Map<Long, AppelRequest.Absent> absents = new HashMap<>();
        for (AppelRequest.Absent a : Optional.ofNullable(request.absents()).orElse(List.of())) {
            if (!parEleve.containsKey(a.eleveId())) {
                throw Erreurs.invalide("Un élève de la liste n'est pas inscrit dans cette classe.");
            }
            absents.put(a.eleveId(), a);
        }

        for (Inscription inscription : inscrits) {
            Long eleveId = inscription.getEleve().getId();
            Optional<Absence> existante = absenceRepository.findByEleveIdAndDate(eleveId, request.date());
            AppelRequest.Absent absent = absents.get(eleveId);
            if (absent == null) {
                existante.ifPresent(absenceRepository::delete);
            } else if (existante.isPresent()) {
                Absence a = existante.get();
                a.setHeures(absent.heures());
                a.setJustifiee(Boolean.TRUE.equals(absent.justifiee()));
                a.setMotif(absent.motif());
            } else {
                absenceRepository.save(new Absence(inscription.getEleve(), request.date(), absent.heures(),
                        Boolean.TRUE.equals(absent.justifiee()), absent.motif(), annee.getLibelle()));
            }
        }
        absenceRepository.flush();
        return feuilleAppel(request.classeId(), request.date());
    }

    /** Justifier une absence ou corriger le nombre d'heures. */
    @PutMapping("/{id}")
    public AbsenceResponse modifier(@PathVariable Long id, @Valid @RequestBody AbsenceModification request) {
        Absence a = absenceRepository.findById(id).orElseThrow(() -> Erreurs.introuvable("Absence introuvable."));
        verifierAcces(a);
        a.setHeures(request.heures());
        a.setJustifiee(Boolean.TRUE.equals(request.justifiee()));
        a.setMotif(request.motif());
        Absence enregistree = absenceRepository.save(a);
        return toResponse(enregistree, inscriptionsParEleve(enregistree.getAnneeScolaire()).get(enregistree.getEleve().getId()));
    }

    @DeleteMapping("/{id}")
    public void supprimer(@PathVariable Long id) {
        Absence a = absenceRepository.findById(id).orElseThrow(() -> Erreurs.introuvable("Absence introuvable."));
        verifierAcces(a);
        absenceRepository.delete(a);
    }

    private void verifierAcces(Absence a) {
        accesEnseignant.verifierClasse(inscriptionRepository.findByEleveIdAndAnneeScolaire(a.getEleve().getId(), a.getAnneeScolaire())
                .map(i -> i.getClasse().getId()).orElse(null));
    }

    private AnneeScolaire anneeDe(LocalDate date) {
        return anneeRepository.findAll().stream().filter(a -> a.contient(date)).findFirst()
                .orElseThrow(() -> Erreurs.invalide("La date " + date + " n'appartient à aucune année scolaire enregistrée."));
    }

    private Map<Long, Inscription> inscriptionsParEleve(String annee) {
        return inscriptionRepository.findByAnneeScolaire(annee).stream()
                .collect(Collectors.toMap(i -> i.getEleve().getId(), Function.identity(), (a, b) -> a));
    }

    private AbsenceResponse toResponse(Absence a, Inscription inscription) {
        return new AbsenceResponse(a.getId(), a.getEleve().getId(), a.getEleve().getPrenom() + " " + a.getEleve().getNom(),
                inscription != null ? inscription.getClasse().getNom() : "—",
                a.getDate(), a.getHeures(), a.getJustifiee(), a.getMotif(), a.getAnneeScolaire());
    }
}
