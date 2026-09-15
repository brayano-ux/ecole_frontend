package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.NoteRequest;
import com.gestionnaire.gestion.dto.NoteResponse;
import com.gestionnaire.gestion.entity.*;
import com.gestionnaire.gestion.repository.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notes")
public class NoteController {

    private final NoteRepository noteRepository;
    private final EleveRepository eleveRepository;
    private final MatiereRepository matiereRepository;
    private final InscriptionRepository inscriptionRepository;
    private final AffectationMatiereRepository affectationRepository;

    public NoteController(
            NoteRepository noteRepository,
            EleveRepository eleveRepository,
            MatiereRepository matiereRepository,
            InscriptionRepository inscriptionRepository,
            AffectationMatiereRepository affectationRepository
    ) {
        this.noteRepository = noteRepository;
        this.eleveRepository = eleveRepository;
        this.matiereRepository = matiereRepository;
        this.inscriptionRepository = inscriptionRepository;
        this.affectationRepository = affectationRepository;
    }

    @GetMapping
    public List<NoteResponse> getAll(
            @RequestParam(required = false) Long classeId,
            @RequestParam(required = false) String sequence,
            @RequestParam(required = false) String nom
    ) {
        return noteRepository.findAll().stream()
                .filter(n -> classeId == null || classeIdDe(n) != null && classeIdDe(n).equals(classeId))
                .filter(n -> sequence == null || n.getSequence().equals(sequence))
                .filter(n -> nom == null || nom.isBlank() || nomCorrespond(n, nom))
                .map(this::toResponse)
                .toList();
    }

    @GetMapping("/eleve/{eleveId}")
    public List<NoteResponse> getByEleve(@PathVariable Long eleveId) {
        return noteRepository.findByEleveId(eleveId).stream()
                .map(this::toResponse)
                .toList();
    }

    @PostMapping
    public NoteResponse create(@RequestBody NoteRequest request) {
        if (request.eleveId() == null || request.eleveId() <= 0) {
            throw new RuntimeException("Veuillez sélectionner un élève valide.");
        }

        Eleve eleve = eleveRepository.findById(request.eleveId())
                .orElseThrow(() -> new RuntimeException("Élève introuvable"));
        Matiere matiere = matiereRepository.findById(request.matiereId())
                .orElseThrow(() -> new RuntimeException("Matière introuvable"));

        Note note = new Note(eleve, matiere, request.valeur(), request.sequence(), request.anneeScolaire());
        return toResponse(noteRepository.save(note));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        noteRepository.deleteById(id);
    }

    private Inscription trouverInscription(Note n) {
        return inscriptionRepository.findAll().stream()
                .filter(i -> i.getEleve().getId().equals(n.getEleve().getId())
                        && i.getAnneeScolaire().equals(n.getAnneeScolaire()))
                .findFirst()
                .orElse(null);
    }

    private Long classeIdDe(Note n) {
        Inscription i = trouverInscription(n);
        return i != null ? i.getClasse().getId() : null;
    }

    private boolean nomCorrespond(Note n, String nom) {
        String nomComplet = (n.getEleve().getPrenom() + " " + n.getEleve().getNom()).toLowerCase();
        return nomComplet.contains(nom.toLowerCase());
    }

    private NoteResponse toResponse(Note n) {
        Inscription inscription = trouverInscription(n);
        String classeNom = inscription != null ? inscription.getClasse().getNom() : "—";

        Integer coefficient = 1; // valeur de repli si aucune affectation n'existe
        if (inscription != null) {
            coefficient = affectationRepository
                    .findByClasseIdAndMatiereId(inscription.getClasse().getId(), n.getMatiere().getId())
                    .map(AffectationMatiere::getCoefficient)
                    .orElse(1);
        }

        return new NoteResponse(
                n.getId(),
                n.getEleve().getId(),
                n.getEleve().getPrenom() + " " + n.getEleve().getNom(),
                classeNom,
                n.getMatiere().getId(),
                n.getMatiere().getNom(),
                coefficient,
                n.getValeur(),
                n.getSequence(),
                n.getAnneeScolaire()
        );
    }
}