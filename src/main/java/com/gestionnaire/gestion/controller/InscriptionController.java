package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.InscriptionRequest;
import com.gestionnaire.gestion.dto.InscriptionResponse;
import com.gestionnaire.gestion.entity.Classe;
import com.gestionnaire.gestion.entity.Eleve;
import com.gestionnaire.gestion.entity.Inscription;
import com.gestionnaire.gestion.repository.ClasseRepository;
import com.gestionnaire.gestion.repository.EleveRepository;
import com.gestionnaire.gestion.repository.InscriptionRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/inscriptions")
public class InscriptionController {

    private final InscriptionRepository inscriptionRepository;
    private final EleveRepository eleveRepository;
    private final ClasseRepository classeRepository;

    public InscriptionController(
            InscriptionRepository inscriptionRepository,
            EleveRepository eleveRepository,
            ClasseRepository classeRepository
    ) {
        this.inscriptionRepository = inscriptionRepository;
        this.eleveRepository = eleveRepository;
        this.classeRepository = classeRepository;
    }

    @GetMapping
    public List<InscriptionResponse> getAll() {
        return inscriptionRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @PostMapping
    public InscriptionResponse create(@RequestBody InscriptionRequest request) {
        Eleve eleve = eleveRepository.findById(request.eleveId())
                .orElseThrow(() -> new RuntimeException("Élève introuvable"));

        Classe classe = classeRepository.findById(request.classeId())
                .orElseThrow(() -> new RuntimeException("Classe introuvable"));

        Boolean redoublant = request.redoublant() != null ? request.redoublant() : false;

        Inscription inscription = new Inscription(
                eleve, classe, request.anneeScolaire(), request.dateInscription(), redoublant
        );

        return toResponse(inscriptionRepository.save(inscription));
    }
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        inscriptionRepository.deleteById(id);
    }

    private InscriptionResponse toResponse(Inscription i) {
        return new InscriptionResponse(
                i.getId(),
                i.getEleve().getId(),
                i.getEleve().getPrenom() + " " + i.getEleve().getNom(),
                i.getClasse().getId(),
                i.getClasse().getNom(),
                i.getAnneeScolaire(),
                i.getDateInscription()
        );
    }
}