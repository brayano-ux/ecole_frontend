package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.CompteDtos.*;
import com.gestionnaire.gestion.entity.Role;
import com.gestionnaire.gestion.entity.User;
import com.gestionnaire.gestion.exception.Erreurs;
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

    public CompteController(UserRepository userRepository, PasswordEncoder passwordEncoder,
                            UtilisateurCourant utilisateurCourant) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.utilisateurCourant = utilisateurCourant;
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

    private User trouver(Long id) {
        return userRepository.findById(id).orElseThrow(() -> Erreurs.introuvable("Compte introuvable."));
    }

    private CompteResponse toResponse(User u) {
        return new CompteResponse(u.getId(), u.getNom(), u.getEmail(), u.getRole().name());
    }
}
