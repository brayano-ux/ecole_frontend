package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.NoteRequest;
import com.gestionnaire.gestion.dto.NoteResponse;
import com.gestionnaire.gestion.entity.Eleve;
import com.gestionnaire.gestion.entity.Matiere;
import com.gestionnaire.gestion.entity.Note;
import com.gestionnaire.gestion.repository.EleveRepository;
import com.gestionnaire.gestion.repository.MatiereRepository;
import com.gestionnaire.gestion.repository.NoteRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notes")
public class NoteController {

    private final NoteRepository noteRepository;
    private final EleveRepository eleveRepository;
    private final MatiereRepository matiereRepository;

    public NoteController(NoteRepository noteRepository, EleveRepository eleveRepository, MatiereRepository matiereRepository) {
        this.noteRepository = noteRepository;
        this.eleveRepository = eleveRepository;
        this.matiereRepository = matiereRepository;
    }

    @GetMapping
    public List<NoteResponse> getAll() {
        return noteRepository.findAll().stream().map(this::toResponse).toList();
    }

    @PostMapping
    public NoteResponse create(@RequestBody NoteRequest request) {
        Eleve eleve = eleveRepository.findById(request.eleveId())
                .orElseThrow(() -> new RuntimeException("Élève introuvable"));
        Matiere matiere = matiereRepository.findById(request.matiereId())
                .orElseThrow(() -> new RuntimeException("Matière introuvable"));

        Note note = new Note(eleve, matiere, request.valeur(), request.trimestre(), request.anneeScolaire());
        return toResponse(noteRepository.save(note));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        noteRepository.deleteById(id);
    }

    private NoteResponse toResponse(Note n) {
        return new NoteResponse(
                n.getId(),
                n.getEleve().getId(),
                n.getEleve().getPrenom() + " " + n.getEleve().getNom(),
                n.getMatiere().getId(),
                n.getMatiere().getNom(),
                n.getMatiere().getCoefficient(),
                n.getValeur(),
                n.getTrimestre(),
                n.getAnneeScolaire()
        );
    }
}