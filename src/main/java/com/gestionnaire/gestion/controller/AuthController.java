package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.CompteDtos.ChangementMotDePasse;
import com.gestionnaire.gestion.dto.CompteDtos.CompteResponse;
import com.gestionnaire.gestion.dto.LoginRequest;
import com.gestionnaire.gestion.dto.LoginResponse;
import com.gestionnaire.gestion.entity.User;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.UserRepository;
import com.gestionnaire.gestion.security.JwtService;
import com.gestionnaire.gestion.security.UtilisateurCourant;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final UtilisateurCourant utilisateurCourant;

    public AuthController(UserRepository userRepository, JwtService jwtService,
                          PasswordEncoder passwordEncoder, UtilisateurCourant utilisateurCourant) {
        this.userRepository = userRepository;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.utilisateurCourant = utilisateurCourant;
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest request) {
        if (request.email() == null || request.motDePasse() == null) {
            throw identifiantsIncorrects();
        }
        User user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(this::identifiantsIncorrects);

        if (!passwordEncoder.matches(request.motDePasse(), user.getMotDePasse())) {
            throw identifiantsIncorrects();
        }

        String token = jwtService.generateToken(user.getId(), user.getRole().name());
        return new LoginResponse(token, new LoginResponse.UserInfo(
                user.getId(), user.getNom(), user.getRole().name()
        ));
    }

    /** Informations du compte connecté. */
    @GetMapping("/me")
    public CompteResponse moi() {
        User u = utilisateurCourant.compte();
        return new CompteResponse(u.getId(), u.getNom(), u.getEmail(), u.getRole().name());
    }

    /** Changement de son propre mot de passe. */
    @PutMapping("/mot-de-passe")
    public void changerMotDePasse(@Valid @RequestBody ChangementMotDePasse request) {
        User u = utilisateurCourant.compte();
        if (!passwordEncoder.matches(request.ancienMotDePasse(), u.getMotDePasse())) {
            throw Erreurs.invalide("Le mot de passe actuel est incorrect.");
        }
        u.setMotDePasse(passwordEncoder.encode(request.nouveauMotDePasse()));
        userRepository.save(u);
    }

    private ResponseStatusException identifiantsIncorrects() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Email ou mot de passe incorrect.");
    }
}
