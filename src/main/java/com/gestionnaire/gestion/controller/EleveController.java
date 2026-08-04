package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.EleveRequest;
import com.gestionnaire.gestion.dto.EleveResponse;
import com.gestionnaire.gestion.entity.Eleve;
import com.gestionnaire.gestion.repository.EleveRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/eleves")
public class EleveController {

    private final EleveRepository eleveRepository;

    public EleveController(EleveRepository eleveRepository) {
        this.eleveRepository = eleveRepository;
    }

    @GetMapping
    public List<EleveResponse> getAll() {
        return eleveRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @GetMapping("/{id}")
    public EleveResponse getById(@PathVariable Long id) {
        Eleve eleve = eleveRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Élève introuvable"));
        return toResponse(eleve);
    }

    @PostMapping
    public EleveResponse create(@RequestBody EleveRequest request) {
        Eleve eleve = new Eleve(
                request.nom(), request.prenom(), request.dateNaissance(),
                request.sexe(), request.nomParent(), request.telephoneParent(),
                request.matricule(), request.lieuNaissance()
        );
        return toResponse(eleveRepository.save(eleve));
    }

    @PutMapping("/{id}")
    public EleveResponse update(@PathVariable Long id, @RequestBody EleveRequest request) {
        Eleve eleve = eleveRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Élève introuvable"));
        eleve.setNom(request.nom());
        eleve.setPrenom(request.prenom());
        eleve.setDateNaissance(request.dateNaissance());
        eleve.setSexe(request.sexe());
        eleve.setNomParent(request.nomParent());
        eleve.setTelephoneParent(request.telephoneParent());
        eleve.setMatricule(request.matricule());
        eleve.setLieuNaissance(request.lieuNaissance());
        return toResponse(eleveRepository.save(eleve));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        eleveRepository.deleteById(id);
    }

    private EleveResponse toResponse(Eleve eleve) {
        return new EleveResponse(
                eleve.getId(), eleve.getNom(), eleve.getPrenom(),
                eleve.getDateNaissance(), eleve.getSexe(),
                eleve.getNomParent(), eleve.getTelephoneParent(),
                eleve.getMatricule(), eleve.getLieuNaissance()
        );
    }
}