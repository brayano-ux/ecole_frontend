package com.gestionnaire.gestion.security;

import com.gestionnaire.gestion.entity.Role;
import com.gestionnaire.gestion.entity.User;
import com.gestionnaire.gestion.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Comparator;

/**
 * Secours quand plus personne ne connaît le mot de passe d'un administrateur.
 * Demandé uniquement sur le PC serveur, par un administrateur Windows (le dossier des données
 * lui est réservé) : le serveur donne alors un mot de passe provisoire au compte administrateur.
 */
@Component
public class RecuperationAdmin {

    /** Sans 0/O, 1/l/I : lisible sans confusion quand on le recopie. */
    private static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
    private static final Logger log = LoggerFactory.getLogger(RecuperationAdmin.class);

    private final UserRepository users;
    private final PasswordEncoder encodeur;
    private final LimiteConnexions limite;
    private final SecureRandom hasard = new SecureRandom();

    public RecuperationAdmin(UserRepository users, PasswordEncoder encodeur, LimiteConnexions limite) {
        this.users = users;
        this.encodeur = encodeur;
        this.limite = limite;
    }

    public record Resultat(String email, String nom, String motDePasse) {}

    /**
     * @param email compte administrateur visé ; vide = le premier administrateur créé
     *              (celui de la première configuration)
     */
    @Transactional
    public Resultat reinitialiser(String email) {
        User admin;
        if (email != null && !email.isBlank()) {
            admin = users.findByEmailIgnoreCase(email.trim())
                    .orElseThrow(() -> new IllegalArgumentException("Aucun compte avec l'email « " + email.trim() + " »."));
            if (admin.getRole() != Role.ADMIN) {
                throw new IllegalArgumentException("Le compte « " + admin.getEmail() + " » n'est pas un compte administrateur.");
            }
        } else {
            admin = users.findAll().stream()
                    .filter(u -> u.getRole() == Role.ADMIN)
                    .min(Comparator.comparing(User::getId))
                    .orElseThrow(() -> new IllegalArgumentException("Aucun compte administrateur : faites la première configuration."));
        }
        String provisoire = motDePasseProvisoire();
        admin.setMotDePasse(encodeur.encode(provisoire));
        users.save(admin);
        limite.oublierCompte(admin.getEmail());
        log.warn("Mot de passe du compte administrateur {} réinitialisé par le raccourci de secours de ce PC.", admin.getEmail());
        return new Resultat(admin.getEmail(), admin.getNom(), provisoire);
    }

    private String motDePasseProvisoire() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 12; i++) {
            if (i == 4 || i == 8) sb.append('-');
            sb.append(ALPHABET.charAt(hasard.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
