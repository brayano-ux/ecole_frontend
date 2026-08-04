package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.RecetteRequest;
import com.gestionnaire.gestion.dto.RecetteResponse;
import com.gestionnaire.gestion.entity.Recette;
import com.gestionnaire.gestion.repository.RecetteRepository;
import org.springframework.web.bind.annotation.*;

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
                .map(this::toResponse)
                .toList();
    }

    @PostMapping
    public RecetteResponse create(@RequestBody RecetteRequest request) {
        Recette recette = new Recette(request.libelle(), request.montant(), request.source(), request.dateRecette());
        return toResponse(recetteRepository.save(recette));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        recetteRepository.deleteById(id);
    }

    private RecetteResponse toResponse(Recette r) {
        return new RecetteResponse(r.getId(), r.getLibelle(), r.getMontant(), r.getSource(), r.getDateRecette());
    }
}