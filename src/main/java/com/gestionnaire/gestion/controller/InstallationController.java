package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.LoginResponse;
import com.gestionnaire.gestion.entity.Etablissement;
import com.gestionnaire.gestion.entity.Role;
import com.gestionnaire.gestion.entity.User;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.EtablissementRepository;
import com.gestionnaire.gestion.repository.UserRepository;
import com.gestionnaire.gestion.security.JwtService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;

/**
 * Premier lancement : tant qu'aucun compte n'existe, permet de créer le compte administrateur
 * (et de nommer l'établissement). Fermé dès qu'un compte existe.
 */
@RestController
@RequestMapping("/api/installation")
public class InstallationController {

    /**
     * installationIci : la première configuration peut se faire depuis ce poste
     * (sur un serveur multi-postes, seulement depuis le PC serveur lui-même).
     */
    public record Etat(boolean aInstaller, boolean modeBureau, boolean modeServeur, boolean installationIci) {}

    public record InstallationRequest(
            @NotBlank(message = "Le nom de l'établissement est obligatoire.") @Size(max = 200) String nomEtablissement,
            @Size(max = 200) String nomEtablissementEn,
            @Size(max = 100) String ville,
            @Size(max = 100) String telephone,
            @NotBlank(message = "Votre nom est obligatoire.") @Size(max = 100) String nom,
            @NotBlank(message = "L'email est obligatoire.") @Email(message = "Email invalide.") String email,
            @NotBlank(message = "Le mot de passe est obligatoire.")
            @Size(min = 8, message = "Le mot de passe doit contenir au moins 8 caractères.") String motDePasse
    ) {}

    private final UserRepository userRepository;
    private final EtablissementRepository etablissementRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final boolean modeBureau;
    private final boolean modeServeur;

    public InstallationController(UserRepository userRepository, EtablissementRepository etablissementRepository,
                                  PasswordEncoder passwordEncoder, JwtService jwtService, Environment env) {
        this.userRepository = userRepository;
        this.etablissementRepository = etablissementRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.modeBureau = Arrays.asList(env.getActiveProfiles()).contains("bureau");
        this.modeServeur = Arrays.asList(env.getActiveProfiles()).contains("serveur");
    }

    @GetMapping
    public Etat etat(HttpServletRequest http) {
        return new Etat(userRepository.count() == 0, modeBureau, modeServeur, installationPermise(http));
    }

    /** Sur le serveur de l'école, personne d'autre sur le réseau ne peut s'attribuer le compte administrateur. */
    private boolean installationPermise(HttpServletRequest http) {
        if (!modeServeur) return true;
        try {
            return java.net.InetAddress.getByName(http.getRemoteAddr()).isLoopbackAddress();
        } catch (Exception e) {
            return false;
        }
    }

    /** Crée le premier compte (administrateur) et connecte directement l'utilisateur. */
    @PostMapping
    @Transactional
    public synchronized LoginResponse installer(@Valid @RequestBody InstallationRequest r, HttpServletRequest http) {
        if (!installationPermise(http)) {
            throw Erreurs.interdit("La première configuration se fait sur le PC serveur de l'école.");
        }
        if (userRepository.count() > 0) {
            throw Erreurs.conflit("L'application est déjà configurée : connectez-vous avec votre compte.");
        }
        User admin = userRepository.save(new User(r.nom().trim(), r.email().trim().toLowerCase(),
                passwordEncoder.encode(r.motDePasse()), Role.ADMIN));

        Etablissement e = etablissementRepository.findById(1L).orElseGet(Etablissement::new);
        // Une nouvelle installation part d'un en-tête vierge (pas celui d'une autre école)
        e.setNomFr(r.nomEtablissement().trim().toUpperCase());
        e.setNomEn(texte(r.nomEtablissementEn()).toUpperCase());
        e.setVille(texte(r.ville()));
        e.setTelephone(texte(r.telephone()));
        etablissementRepository.save(e);

        String token = jwtService.generateToken(admin.getId(), admin.getRole().name());
        return new LoginResponse(token, new LoginResponse.UserInfo(admin.getId(), admin.getNom(), admin.getRole().name()));
    }

    private static String texte(String v) {
        return v == null ? "" : v.trim();
    }
}
