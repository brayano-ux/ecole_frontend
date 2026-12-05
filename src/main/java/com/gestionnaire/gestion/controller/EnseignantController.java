package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.AffectationMatiereResponse;
import com.gestionnaire.gestion.dto.EnseignantRequest;
import com.gestionnaire.gestion.dto.EnseignantResponse;
import com.gestionnaire.gestion.entity.Enseignant;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.AffectationMatiereRepository;
import com.gestionnaire.gestion.repository.ClasseRepository;
import com.gestionnaire.gestion.repository.EnseignantRepository;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/enseignants")
public class EnseignantController {

    private final EnseignantRepository enseignantRepository;
    private final AffectationMatiereRepository affectationRepository;
    private final ClasseRepository classeRepository;
    private final com.gestionnaire.gestion.repository.UserRepository userRepository;

    public EnseignantController(EnseignantRepository enseignantRepository,
                                AffectationMatiereRepository affectationRepository,
                                ClasseRepository classeRepository,
                                com.gestionnaire.gestion.repository.UserRepository userRepository) {
        this.userRepository = userRepository;
        this.enseignantRepository = enseignantRepository;
        this.affectationRepository = affectationRepository;
        this.classeRepository = classeRepository;
    }

    @GetMapping
    public List<EnseignantResponse> getAll() {
        return enseignantRepository.findAll().stream()
                .sorted(Comparator.comparing(Enseignant::getNom, String.CASE_INSENSITIVE_ORDER))
                .map(this::toResponse).toList();
    }

    @GetMapping("/{id}")
    public EnseignantResponse getById(@PathVariable Long id) {
        return toResponse(trouver(id));
    }

    /** Matières et classes enseignées par cet enseignant. */
    @GetMapping("/{id}/affectations")
    public List<AffectationMatiereResponse> affectations(@PathVariable Long id) {
        trouver(id);
        return affectationRepository.findByEnseignantId(id).stream()
                .map(AffectationMatiereController::toResponse).toList();
    }

    @PostMapping
    public EnseignantResponse create(@Valid @RequestBody EnseignantRequest request) {
        String email = email(request);
        verifierEmailLibre(email, null);
        Enseignant enseignant = new Enseignant(
                request.nom().trim(), request.prenom().trim(), request.matiere().trim(), request.telephone().trim(), email
        );
        return toResponse(enseignantRepository.save(enseignant));
    }

    @PutMapping("/{id}")
    public EnseignantResponse update(@PathVariable Long id, @Valid @RequestBody EnseignantRequest request) {
        Enseignant enseignant = trouver(id);
        String email = email(request);
        verifierEmailLibre(email, id);
        enseignant.setNom(request.nom().trim());
        enseignant.setPrenom(request.prenom().trim());
        enseignant.setMatiere(request.matiere().trim());
        enseignant.setTelephone(request.telephone().trim());
        enseignant.setEmail(email);
        return toResponse(enseignantRepository.save(enseignant));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        Enseignant enseignant = trouver(id);
        if (!classeRepository.findByProfesseurPrincipalId(id).isEmpty()) {
            throw Erreurs.conflit("Impossible de supprimer cet enseignant : il est professeur principal d'une classe. Changez d'abord le professeur principal.");
        }
        if (userRepository.findByEnseignantId(id).isPresent()) {
            throw Erreurs.conflit("Impossible de supprimer cet enseignant : un compte de connexion lui est relié. Supprimez ou modifiez d'abord ce compte.");
        }
        if (!affectationRepository.findByEnseignantId(id).isEmpty()) {
            throw Erreurs.conflit("Impossible de supprimer cet enseignant : des matières lui sont attribuées dans des classes. Réattribuez-les d'abord.");
        }
        enseignantRepository.delete(enseignant);
    }

    private String email(EnseignantRequest request) {
        return request.email() == null || request.email().isBlank() ? null : request.email().trim().toLowerCase();
    }

    private void verifierEmailLibre(String email, Long idActuel) {
        if (email == null) return;
        boolean pris = enseignantRepository.findAll().stream()
                .anyMatch(e -> email.equalsIgnoreCase(e.getEmail()) && !e.getId().equals(idActuel));
        if (pris) throw Erreurs.conflit("Un autre enseignant utilise déjà l'email " + email + ".");
    }

    private Enseignant trouver(Long id) {
        return enseignantRepository.findById(id).orElseThrow(() -> Erreurs.introuvable("Enseignant introuvable."));
    }

    private EnseignantResponse toResponse(Enseignant e) {
        return new EnseignantResponse(e.getId(), e.getNom(), e.getPrenom(), e.getMatiere(), e.getTelephone(), e.getEmail());
    }
}