package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.RecetteRequest;
import com.gestionnaire.gestion.dto.RecetteResponse;
import com.gestionnaire.gestion.entity.Recette;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.RecetteRepository;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/recettes")
public class RecetteController {

    private final RecetteRepository recetteRepository;

    public RecetteController(RecetteRepository recetteRepository) {
        this.recetteRepository = recetteRepository;
    }

    @GetMapping
    public List<RecetteResponse> getAll() {
        return recetteRepository.findAll().stream()
                .sorted(Comparator.comparing(Recette::getDateRecette).reversed())
                .map(this::toResponse).toList();
    }

    @GetMapping("/{id}")
    public RecetteResponse getById(@PathVariable Long id) {
        return toResponse(trouver(id));
    }

    @PostMapping
    public RecetteResponse create(@Valid @RequestBody RecetteRequest request) {
        Recette recette = new Recette(request.libelle().trim(), request.montant(), request.source().trim(), request.dateRecette());
        return toResponse(recetteRepository.save(recette));
    }

    @PutMapping("/{id}")
    public RecetteResponse update(@PathVariable Long id, @Valid @RequestBody RecetteRequest request) {
        Recette recette = trouver(id);
        recette.setLibelle(request.libelle().trim());
        recette.setMontant(request.montant());
        recette.setSource(request.source().trim());
        recette.setDateRecette(request.dateRecette());
        return toResponse(recetteRepository.save(recette));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        recetteRepository.delete(trouver(id));
    }

    private Recette trouver(Long id) {
        return recetteRepository.findById(id).orElseThrow(() -> Erreurs.introuvable("Recette introuvable."));
    }

    private RecetteResponse toResponse(Recette r) {
        return new RecetteResponse(r.getId(), r.getLibelle(), r.getMontant(), r.getSource(), r.getDateRecette());
    }
}