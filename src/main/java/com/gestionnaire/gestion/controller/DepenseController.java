package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.DepenseRequest;
import com.gestionnaire.gestion.dto.DepenseResponse;
import com.gestionnaire.gestion.entity.Depense;
import com.gestionnaire.gestion.repository.DepenseRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/depenses")
public class DepenseController {

    private final DepenseRepository depenseRepository;

    public DepenseController(DepenseRepository depenseRepository) {
        this.depenseRepository = depenseRepository;
    }

    @GetMapping
    public List<DepenseResponse> getAll() {
        return depenseRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @PostMapping
    public DepenseResponse create(@RequestBody DepenseRequest request) {
        Depense depense = new Depense(request.libelle(), request.montant(), request.categorie(), request.dateDepense());
        return toResponse(depenseRepository.save(depense));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        depenseRepository.deleteById(id);
    }

    private DepenseResponse toResponse(Depense d) {
        return new DepenseResponse(d.getId(), d.getLibelle(), d.getMontant(), d.getCategorie(), d.getDateDepense());
    }
}