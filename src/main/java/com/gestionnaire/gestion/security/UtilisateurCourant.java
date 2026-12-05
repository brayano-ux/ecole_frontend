package com.gestionnaire.gestion.security;

import com.gestionnaire.gestion.entity.User;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Donne accès au compte de la personne connectée. */
@Component
public class UtilisateurCourant {

    private final UserRepository userRepository;

    public UtilisateurCourant(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public Long id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Non connecté.");
        }
        try {
            return Long.valueOf(auth.getName());
        } catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Non connecté.");
        }
    }

    public User compte() {
        return userRepository.findById(id()).orElseThrow(() -> Erreurs.introuvable("Compte introuvable."));
    }
}
