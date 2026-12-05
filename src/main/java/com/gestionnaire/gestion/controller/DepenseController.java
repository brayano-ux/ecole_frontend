package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.DepenseRequest;
import com.gestionnaire.gestion.dto.DepenseResponse;
import com.gestionnaire.gestion.entity.Depense;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.DepenseRepository;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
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
                .sorted(Comparator.comparing(Depense::getDateDepense).reversed())
                .map(this::toResponse).toList();
    }

    @GetMapping("/{id}")
    public DepenseResponse getById(@PathVariable Long id) {
        return toResponse(trouver(id));
    }

    @PostMapping
    public DepenseResponse create(@Valid @RequestBody DepenseRequest request) {
        Depense depense = new Depense(request.libelle().trim(), request.montant(), request.categorie().trim(), request.dateDepense());
        return toResponse(depenseRepository.save(depense));
    }

    @PutMapping("/{id}")
    public DepenseResponse update(@PathVariable Long id, @Valid @RequestBody DepenseRequest request) {
        Depense depense = trouver(id);
        depense.setLibelle(request.libelle().trim());
        depense.setMontant(request.montant());
        depense.setCategorie(request.categorie().trim());
        depense.setDateDepense(request.dateDepense());
        return toResponse(depenseRepository.save(depense));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        depenseRepository.delete(trouver(id));
    }

    private Depense trouver(Long id) {
        return depenseRepository.findById(id).orElseThrow(() -> Erreurs.introuvable("Dépense introuvable."));
    }

    private DepenseResponse toResponse(Depense d) {
        return new DepenseResponse(d.getId(), d.getLibelle(), d.getMontant(), d.getCategorie(), d.getDateDepense());
    }
}