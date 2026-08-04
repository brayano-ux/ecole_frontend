package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.ClasseRequest;
import com.gestionnaire.gestion.dto.ClasseResponse;
import com.gestionnaire.gestion.entity.Classe;
import com.gestionnaire.gestion.repository.ClasseRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/classes")
public class ClasseController {

    private final ClasseRepository classeRepository;

    public ClasseController(ClasseRepository classeRepository) {
        this.classeRepository = classeRepository;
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