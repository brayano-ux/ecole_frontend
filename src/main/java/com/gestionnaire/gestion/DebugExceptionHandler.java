package com.gestionnaire.gestion.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

@ControllerAdvice
public class DebugExceptionHandler {

    @ExceptionHandler(Throwable.class)
    public ResponseEntity<String> handleException(Throwable ex) {
        System.err.println("=== DEBUT CAUSE EXACTE DE L'ERREUR ===");
        ex.printStackTrace(); // Affiche la ligne exacte du fichier Java qui plante
        System.err.println("=== FIN CAUSE EXACTE DE L'ERREUR ===");

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("CAUSE EXACTE : " + ex.getClass().getName() + " - " + ex.getMessage());
    }
}