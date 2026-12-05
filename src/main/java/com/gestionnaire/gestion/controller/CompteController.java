package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.CompteDtos.*;
import com.gestionnaire.gestion.entity.Enseignant;
import com.gestionnaire.gestion.entity.Role;
import com.gestionnaire.gestion.entity.User;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.EnseignantRepository;
import com.gestionnaire.gestion.repository.UserRepository;
import com.gestionnaire.gestion.security.UtilisateurCourant;
import jakarta.validation.Valid;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;

/** Gestion des comptes utilisateurs (réservée aux administrateurs, voir SecurityConfig). */
@RestController
@RequestMapping("/api/comptes")
public class CompteController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UtilisateurCourant utilisateurCourant;
    private final EnseignantRepository enseignantRepository;

    public CompteController(UserRepository userRepository, PasswordEncoder passwordEncoder,
                            UtilisateurCourant utilisateurCourant, EnseignantRepository enseignantRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.utilisateurCourant = utilisateurCourant;
        this.enseignantRepository = enseignantRepository;
    }

    @GetMapping
    public List<CompteResponse> liste() {
        return userRepository.findAll().stream()
                .sorted(Comparator.comparing(User::getNom, String.CASE_INSENSITIVE_ORDER))
                .map(this::toResponse)
                .toList();
    }

    @PostMapping
    public CompteResponse creer(@Valid @RequestBody CompteCreation request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw Erreurs.conflit("Un compte existe déjà avec cet email.");
        }
        User user = new User(request.nom().trim(), email, passwordEncoder.encode(request.motDePasse()), request.role());
        user.setEnseignant(ficheEnseignant(request.role(), request.enseignantId(), null));
        return toResponse(userRepository.save(user));
    }

    @PutMapping("/{id}")
    public CompteResponse modifier(@PathVariable Long id, @Valid @RequestBody CompteModification request) {
        User user = trouver(id);
        String email = request.email().trim().toLowerCase();
        userRepository.findByEmailIgnoreCase(email)
                .filter(autre -> !autre.getId().equals(id))
                .ifPresent(autre -> { throw Erreurs.conflit("Un autre compte utilise déjà cet email."); });

        if (user.getRole() == Role.ADMIN && request.role() != Role.ADMIN && userRepository.countByRole(Role.ADMIN) <= 1) {
            throw Erreurs.conflit("Impossible de retirer le rôle ADMIN au dernier administrateur.");
        }

        user.setNom(request.nom().trim());
        user.setEmail(email);
        user.setRole(request.role());
        user.setEnseignant(ficheEnseignant(request.role(), request.enseignantId(), id));
        return toResponse(userRepository.save(user));
    }

    /** Réinitialisation du mot de passe par un administrateur (mot de passe oublié). */
    @PutMapping("/{id}/mot-de-passe")
    public void reinitialiserMotDePasse(@PathVariable Long id, @Valid @RequestBody NouveauMotDePasse request) {
        User user = trouver(id);
        user.setMotDePasse(passwordEncoder.encode(request.motDePasse()));
        userRepository.save(user);
    }

    @DeleteMapping("/{id}")
    public void supprimer(@PathVariable Long id) {
        User user = trouver(id);
        if (user.getId().equals(utilisateurCourant.id())) {
            throw Erreurs.conflit("Vous ne pouvez pas supprimer votre propre compte.");
        }
        if (user.getRole() == Role.ADMIN && userRepository.countByRole(Role.ADMIN) <= 1) {
            throw Erreurs.conflit("Impossible de supprimer le dernier administrateur.");
        }
        userRepository.delete(user);
    }

    /** Un compte ENSEIGNANT doit être relié à une fiche enseignant, et une fiche à un seul compte. */
    private Enseignant ficheEnseignant(Role role, Long enseignantId, Long compteId) {
        if (role != Role.ENSEIGNANT) {
            return null;
        }
        if (enseignantId == null) {
            throw Erreurs.invalide("Choisissez la fiche enseignant à relier à ce compte.");
        }
        Enseignant fiche = enseignantRepository.findById(enseignantId)
                .orElseThrow(() -> Erreurs.invalide("Fiche enseignant introuvable."));
        userRepository.findByEnseignantId(enseignantId)
                .filter(autre -> !autre.getId().equals(compteId))
                .ifPresent(autre -> {
                    throw Erreurs.conflit(fiche.getPrenom() + " " + fiche.getNom() + " a déjà un compte (" + autre.getEmail() + ").");
                });
        return fiche;
    }

    private User trouver(Long id) {
        return userRepository.findById(id).orElseThrow(() -> Erreurs.introuvable("Compte introuvable."));
    }

    private CompteResponse toResponse(User u) {
        return CompteResponse.de(u);
    }
}
