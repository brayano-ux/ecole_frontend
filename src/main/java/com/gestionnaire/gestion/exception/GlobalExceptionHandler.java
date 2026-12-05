package com.gestionnaire.gestion.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * Transforme toutes les erreurs en réponse JSON { "message": "..." } avec le bon code HTTP.
 * Aucune trace technique n'est envoyée au navigateur ; elle est seulement écrite dans les logs.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> statut(ResponseStatusException ex) {
        String message = ex.getReason() != null ? ex.getReason() : "Erreur.";
        return reponse(ex.getStatusCode(), message);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> validation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getDefaultMessage())
                .distinct()
                .collect(Collectors.joining(" "));
        return reponse(HttpStatus.BAD_REQUEST, message.isBlank() ? "Données invalides." : message);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    public ResponseEntity<Map<String, String>> requeteMalFormee(Exception ex) {
        return reponse(HttpStatus.BAD_REQUEST, "Requête invalide : vérifiez les valeurs saisies (dates, nombres...).");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> integrite(DataIntegrityViolationException ex) {
        String cause = ex.getMostSpecificCause().getMessage();
        log.warn("Contrainte d'intégrité violée : {}", cause);
        String message;
        if (cause != null && cause.toLowerCase().contains("foreign key")) {
            message = "Suppression impossible : cet élément est utilisé ailleurs (notes, paiements, inscriptions, bulletins...). "
                    + "Supprimez ou modifiez d'abord les données liées.";
        } else if (cause != null && cause.toLowerCase().contains("duplicate")) {
            message = "Cet enregistrement existe déjà.";
        } else {
            message = "Opération refusée : les données sont incomplètes ou incohérentes.";
        }
        return reponse(HttpStatus.CONFLICT, message);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, String>> accesRefuse(AccessDeniedException ex) {
        return reponse(HttpStatus.FORBIDDEN, "Vous n'avez pas les droits pour cette action.");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Map<String, String>> pageInconnue(NoResourceFoundException ex) {
        return reponse(HttpStatus.NOT_FOUND, "Adresse introuvable.");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> autre(Exception ex) {
        log.error("Erreur inattendue", ex);
        return reponse(HttpStatus.INTERNAL_SERVER_ERROR, "Une erreur inattendue est survenue. Réessayez ou contactez l'administrateur.");
    }

    private ResponseEntity<Map<String, String>> reponse(HttpStatusCode statut, String message) {
        return ResponseEntity.status(statut).body(Map.of("message", message));
    }
}
