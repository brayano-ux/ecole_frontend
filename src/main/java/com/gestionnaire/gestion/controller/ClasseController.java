package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.ClasseRequest;
import com.gestionnaire.gestion.dto.ClasseResponse;
import com.gestionnaire.gestion.dto.EleveResponse;
import com.gestionnaire.gestion.entity.Classe;
import com.gestionnaire.gestion.entity.Eleve;
import com.gestionnaire.gestion.entity.Inscription;
import com.gestionnaire.gestion.repository.ClasseRepository;
import com.gestionnaire.gestion.repository.InscriptionRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/classes")
public class ClasseController {

    private final ClasseRepository classeRepository;
    private final InscriptionRepository inscriptionRepository;

    public ClasseController(ClasseRepository classeRepository, InscriptionRepository inscriptionRepository) {
        this.classeRepository = classeRepository;
        this.inscriptionRepository = inscriptionRepository;
    }

    @GetMapping
    public List<ClasseResponse> getAll() {
        return classeRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @GetMapping("/{id}")
    public ClasseResponse getById(@PathVariable Long id) {
        Classe classe = classeRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Classe introuvable"));
        return toResponse(classe);
    }

    @GetMapping("/{id}/eleves")
    public List<EleveResponse> getEleves(@PathVariable Long id, @RequestParam String anneeScolaire) {
        return inscriptionRepository.findByClasseIdAndAnneeScolaire(id, anneeScolaire).stream()
                .map(i -> {
                    Eleve e = i.getEleve();
                    return new EleveResponse(
                            e.getId(), e.getNom(), e.getPrenom(), e.getDateNaissance(),
                            e.getSexe(), e.getNomParent(), e.getTelephoneParent(),
                            e.getMatricule(), e.getLieuNaissance()
                    );
                })
                .toList();
    }

    @PostMapping
    public ClasseResponse create(@RequestBody ClasseRequest request) {
        Classe classe = new Classe(request.nom(), request.niveau());
        return toResponse(classeRepository.save(classe));
    }

    @PutMapping("/{id}")
    public ClasseResponse update(@PathVariable Long id, @RequestBody ClasseRequest request) {
        Classe classe = classeRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Classe introuvable"));
        classe.setNom(request.nom());
        classe.setNiveau(request.niveau());
        return toResponse(classeRepository.save(classe));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        classeRepository.deleteById(id);
    }

    private ClasseResponse toResponse(Classe classe) {
        return new ClasseResponse(classe.getId(), classe.getNom(), classe.getNiveau());
    }
}