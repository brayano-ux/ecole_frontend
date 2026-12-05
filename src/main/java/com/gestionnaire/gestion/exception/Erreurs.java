package com.gestionnaire.gestion.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Raccourcis pour renvoyer une erreur HTTP avec un message lisible par l'utilisateur. */
public final class Erreurs {

    private Erreurs() {}

    public static ResponseStatusException introuvable(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }

    public static ResponseStatusException invalide(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    public static ResponseStatusException conflit(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    public static ResponseStatusException interdit(String message) {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, message);
    }
}
