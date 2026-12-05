package com.gestionnaire.gestion.service;

import com.gestionnaire.gestion.entity.AnneeScolaire;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.AnneeScolaireRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.regex.Pattern;

@Service
public class AnneeService {

    private static final Pattern FORMAT = Pattern.compile("^(\\d{4})-(\\d{4})$");

    private final AnneeScolaireRepository repository;

    public AnneeService(AnneeScolaireRepository repository) {
        this.repository = repository;
    }

    /** Année marquée comme courante (créée à partir de la date du jour si aucune n'existe). */
    @Transactional
    public AnneeScolaire courante() {
        return repository.findFirstByCouranteTrue().orElseGet(() -> {
            AnneeScolaire annee = repository.findAllByOrderByLibelleDesc().stream().findFirst()
                    .orElseGet(() -> repository.save(AnneeScolaire.parDefaut(libellePourDate(LocalDate.now()))));
            annee.setCourante(true);
            return repository.save(annee);
        });
    }

    /** Libellé fourni, ou celui de l'année courante s'il est vide. Refuse une année inconnue. */
    public AnneeScolaire resoudre(String libelle) {
        if (libelle == null || libelle.isBlank()) {
            return courante();
        }
        return repository.findByLibelle(libelle.trim())
                .orElseThrow(() -> Erreurs.invalide("Année scolaire inconnue : " + libelle
                        + ". Créez-la d'abord dans « Années scolaires »."));
    }

    public String libelle(String libelle) {
        return resoudre(libelle).getLibelle();
    }

    public static void verifierFormat(String libelle) {
        var m = libelle == null ? null : FORMAT.matcher(libelle.trim());
        if (m == null || !m.matches() || Integer.parseInt(m.group(2)) != Integer.parseInt(m.group(1)) + 1) {
            throw Erreurs.invalide("Format d'année scolaire invalide (attendu par exemple : 2026-2027).");
        }
    }

    /** Une année scolaire commence en septembre. */
    public static String libellePourDate(LocalDate date) {
        int debut = date.getMonthValue() >= 9 ? date.getYear() : date.getYear() - 1;
        return debut + "-" + (debut + 1);
    }

    public static String suivante(String libelle) {
        int debut = Integer.parseInt(libelle.substring(0, 4)) + 1;
        return debut + "-" + (debut + 1);
    }
}
