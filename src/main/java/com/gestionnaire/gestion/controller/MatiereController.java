package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.MatiereRequest;
import com.gestionnaire.gestion.dto.MatiereResponse;
import com.gestionnaire.gestion.entity.Matiere;
import com.gestionnaire.gestion.repository.MatiereRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matieres")
public class MatiereController {

    private final MatiereRepository matiereRepository;

    public MatiereController(MatiereRepository matiereRepository) {
        this.matiereRepository = matiereRepository;
    }

    @GetMapping
    public List<MatiereResponse> getAll() {
        return matiereRepository.findAll().stream().map(this::toResponse).toList();
    }

    @PostMapping
    public MatiereResponse create(@RequestBody MatiereRequest request) {
        Integer coefficient = (request.coefficient() != null && request.coefficient() >= 1) ? request.coefficient() : 1;
        Matiere matiere = new Matiere(request.nom(), coefficient);
        return toResponse(matiereRepository.save(matiere));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        matiereRepository.deleteById(id);
    }

    private MatiereResponse toResponse(Matiere m) {
        return new MatiereResponse(m.getId(), m.getNom(), m.getCoefficient());
    }
}