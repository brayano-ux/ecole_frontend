package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.NoteRequest;
import com.gestionnaire.gestion.dto.NoteResponse;
import com.gestionnaire.gestion.entity.*;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.*;
import com.gestionnaire.gestion.security.AccesEnseignant;
import com.gestionnaire.gestion.service.AnneeService;
import com.gestionnaire.gestion.service.CoefficientService;
import com.gestionnaire.gestion.service.Sequences;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/notes")
public class NoteController {

    private final NoteRepository noteRepository;
    private final EleveRepository eleveRepository;
    private final MatiereRepository matiereRepository;
    private final InscriptionRepository inscriptionRepository;
    private final CoefficientService coefficientService;
    private final AnneeService anneeService;
    private final AccesEnseignant accesEnseignant;

    public NoteController(NoteRepository noteRepository, EleveRepository eleveRepository, MatiereRepository matiereRepository,
                          InscriptionRepository inscriptionRepository, CoefficientService coefficientService,
                          AnneeService anneeService, AccesEnseignant accesEnseignant) {
        this.accesEnseignant = accesEnseignant;
        this.noteRepository = noteRepository;
        this.eleveRepository = eleveRepository;
        this.matiereRepository = matiereRepository;
        this.inscriptionRepository = inscriptionRepository;
        this.coefficientService = coefficientService;
        this.anneeService = anneeService;
    }

    /** Notes de l'année (courante par défaut), filtrables par classe, séquence et nom d'élève. */
    @GetMapping
    public List<NoteResponse> getAll(
            @RequestParam(required = false) Long classeId,
            @RequestParam(required = false) String sequence,
            @RequestParam(required = false) String nom,
            @RequestParam(required = false) String anneeScolaire
    ) {
        String annee = anneeService.libelle(anneeScolaire);
        Contexte ctx = contexte(annee);
        Set<Long> classesAutorisees = accesEnseignant.classesAutorisees();
        return noteRepository.findByAnneeScolaire(annee).stream()
                .filter(n -> classesAutorisees == null || classesAutorisees.contains(ctx.classeId(n)))
                .filter(n -> classeId == null || classeId.equals(ctx.classeId(n)))
                .filter(n -> sequence == null || sequence.isBlank() || n.getSequence().equals(sequence))
                .filter(n -> nom == null || nom.isBlank() || nomCorrespond(n, nom))
                .sorted(Comparator.comparing((Note n) -> n.getEleve().getNom())
                        .thenComparing(n -> n.getMatiere().getNom())
                        .thenComparing(Note::getSequence))
                .map(n -> toResponse(n, ctx))
                .toList();
    }

    @GetMapping("/eleve/{eleveId}")
    public List<NoteResponse> getByEleve(@PathVariable Long eleveId) {
        Map<String, Contexte> parAnnee = new java.util.HashMap<>();
        Set<Long> classesAutorisees = accesEnseignant.classesAutorisees();
        return noteRepository.findByEleveId(eleveId).stream()
                .filter(n -> classesAutorisees == null
                        || classesAutorisees.contains(parAnnee.computeIfAbsent(n.getAnneeScolaire(), this::contexte).classeId(n)))
                .map(n -> toResponse(n, parAnnee.computeIfAbsent(n.getAnneeScolaire(), this::contexte)))
                .toList();
    }

    @PostMapping
    public NoteResponse create(@Valid @RequestBody NoteRequest request) {
        Note note = valider(request, null);
        return toResponse(noteRepository.save(note), contexte(note.getAnneeScolaire()));
    }

    @PutMapping("/{id}")
    public NoteResponse update(@PathVariable Long id, @Valid @RequestBody NoteRequest request) {
        Note existante = noteRepository.findById(id).orElseThrow(() -> Erreurs.introuvable("Note introuvable."));
        verifierAcces(existante.getEleve(), existante.getMatiere(), existante.getAnneeScolaire());
        Note valeurs = valider(request, id);
        existante.setEleve(valeurs.getEleve());
        existante.setMatiere(valeurs.getMatiere());
        existante.setValeur(valeurs.getValeur());
        existante.setSequence(valeurs.getSequence());
        existante.setAnneeScolaire(valeurs.getAnneeScolaire());
        return toResponse(noteRepository.save(existante), contexte(existante.getAnneeScolaire()));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        Note note = noteRepository.findById(id).orElseThrow(() -> Erreurs.introuvable("Note introuvable."));
        verifierAcces(note.getEleve(), note.getMatiere(), note.getAnneeScolaire());
        noteRepository.delete(note);
    }

    /** Un enseignant ne modifie que les notes de ses matières dans ses classes. */
    private void verifierAcces(Eleve eleve, Matiere matiere, String annee) {
        Classe classe = inscriptionRepository.findByEleveIdAndAnneeScolaire(eleve.getId(), annee)
                .map(Inscription::getClasse).orElse(null);
        accesEnseignant.verifierNote(classe, matiere);
    }

    /** Contrôles communs à la création et à la modification ; renvoie une note non enregistrée. */
    private Note valider(NoteRequest request, Long idActuel) {
        if (!Sequences.estValide(request.sequence())) {
            throw Erreurs.invalide("Séquence invalide : choisissez entre Séquence 1 et Séquence 6.");
        }
        String annee = anneeService.libelle(request.anneeScolaire());
        Eleve eleve = eleveRepository.findById(request.eleveId())
                .orElseThrow(() -> Erreurs.invalide("Élève introuvable."));
        Matiere matiere = matiereRepository.findById(request.matiereId())
                .orElseThrow(() -> Erreurs.invalide("Matière introuvable."));
        if (inscriptionRepository.findByEleveIdAndAnneeScolaire(eleve.getId(), annee).isEmpty()) {
            throw Erreurs.invalide(eleve.getPrenom() + " " + eleve.getNom() + " n'est inscrit(e) dans aucune classe pour " + annee + ".");
        }
        verifierAcces(eleve, matiere, annee);
        noteRepository.findByEleveIdAndMatiereIdAndSequenceAndAnneeScolaire(eleve.getId(), matiere.getId(), request.sequence(), annee)
                .filter(n -> !n.getId().equals(idActuel))
                .ifPresent(n -> {
                    throw Erreurs.conflit("Une note de " + matiere.getNom() + " existe déjà pour " + eleve.getPrenom() + " "
                            + eleve.getNom() + " en " + request.sequence() + " (" + n.getValeur() + "/20). Modifiez-la plutôt que d'en créer une seconde.");
                });
        return new Note(eleve, matiere, request.valeur(), request.sequence(), annee);
    }

    private boolean nomCorrespond(Note n, String nom) {
        String nomComplet = (n.getEleve().getPrenom() + " " + n.getEleve().getNom()).toLowerCase();
        return nomComplet.contains(nom.toLowerCase().trim());
    }

    /** Inscriptions de l'année et coefficients chargés une seule fois pour toute la liste. */
    private Contexte contexte(String annee) {
        Map<Long, Inscription> inscriptions = inscriptionRepository.findByAnneeScolaire(annee).stream()
                .collect(Collectors.toMap(i -> i.getEleve().getId(), Function.identity(), (a, b) -> a));
        return new Contexte(inscriptions, coefficientService.table());
    }

    private record Contexte(Map<Long, Inscription> inscriptions, CoefficientService.Table coefficients) {
        Long classeId(Note n) {
            Inscription i = inscriptions.get(n.getEleve().getId());
            return i != null ? i.getClasse().getId() : null;
        }
    }

    private NoteResponse toResponse(Note n, Contexte ctx) {
        Inscription inscription = ctx.inscriptions().get(n.getEleve().getId());
        Long classeId = inscription != null ? inscription.getClasse().getId() : null;
        return new NoteResponse(
                n.getId(),
                n.getEleve().getId(),
                n.getEleve().getPrenom() + " " + n.getEleve().getNom(),
                inscription != null ? inscription.getClasse().getNom() : "—",
                n.getMatiere().getId(),
                n.getMatiere().getNom(),
                ctx.coefficients().coefficient(classeId, n.getMatiere()),
                n.getValeur(),
                n.getSequence(),
                n.getAnneeScolaire()
        );
    }
}