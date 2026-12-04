package com.gestionnaire.gestion.config;

import com.gestionnaire.gestion.entity.Role;
import com.gestionnaire.gestion.entity.User;
import com.gestionnaire.gestion.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Crée un compte administrateur au démarrage si la table "users" est vide,
 * pour qu'une installation neuve soit utilisable. Les identifiants viennent de
 * application.properties (app.admin.*), surchargeables par variables d'environnement.
 */
@Component
public class AdminInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.nom}")
    private String nom;

    @Value("${app.admin.email}")
    private String email;

    @Value("${app.admin.password}")
    private String motDePasse;

    public AdminInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }
        userRepository.save(new User(nom, email, passwordEncoder.encode(motDePasse), Role.ADMIN));
        log.warn("Aucun utilisateur trouvé : compte administrateur '{}' créé. Changez son mot de passe.", email);
    }
}
