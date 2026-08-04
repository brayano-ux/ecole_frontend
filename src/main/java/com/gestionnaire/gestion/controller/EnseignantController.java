package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.EnseignantRequest;
import com.gestionnaire.gestion.dto.EnseignantResponse;
import com.gestionnaire.gestion.entity.Enseignant;
import com.gestionnaire.gestion.repository.EnseignantRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/enseignants")
public class EnseignantController {

    private final EnseignantRepository enseignantRepository;

    public EnseignantController(EnseignantRepository enseignantRepository) {
        this.enseignantRepository = enseignantRepository;
    }

    @GetMapping
    public List<EnseignantResponse> getAll() {
        return enseignantRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @GetMapping("/{id}")
    public EnseignantResponse getById(@PathVariable Long id) {
        Enseignant enseignant = enseignantRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Enseignant introuvable"));
        return toResponse(enseignant);
    }

    @PostMapping
    public EnseignantResponse create(@RequestBody EnseignantRequest request) {
        Enseignant enseignant = new Enseignant(
                request.nom(), request.prenom(), request.matiere(), request.telephone(), request.email()
        );
        return toResponse(enseignantRepository.save(enseignant));
    }

    @PutMapping("/{id}")
    public EnseignantResponse update(@PathVariable Long id, @RequestBody EnseignantRequest request) {
        Enseignant enseignant = enseignantRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Enseignant introuvable"));
        enseignant.setNom(request.nom());
        enseignant.setPrenom(request.prenom());
        enseignant.setMatiere(request.matiere());
        enseignant.setTelephone(request.telephone());
        enseignant.setEmail(request.email());
        return toResponse(enseignantRepository.save(enseignant));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        enseignantRepository.deleteById(id);
    }

    private EnseignantResponse toResponse(Enseignant e) {
        return new EnseignantResponse(e.getId(), e.getNom(), e.getPrenom(), e.getMatiere(), e.getTelephone(), e.getEmail());
    }
}