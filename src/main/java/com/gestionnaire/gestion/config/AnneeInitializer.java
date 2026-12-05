package com.gestionnaire.gestion.config;

import com.gestionnaire.gestion.entity.AnneeScolaire;
import com.gestionnaire.gestion.repository.AnneeScolaireRepository;
import com.gestionnaire.gestion.service.AnneeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Au démarrage, crée les années scolaires déjà utilisées dans les données
 * (inscriptions, notes, bulletins) pour que l'application en ait toujours une liste
 * et une année courante.
 */
@Component
@Order(1)
public class AnneeInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AnneeInitializer.class);
    private static final Pattern FORMAT = Pattern.compile("^\\d{4}-\\d{4}$");

    private final AnneeScolaireRepository repository;
    private final AnneeService anneeService;
    private final JdbcTemplate jdbc;

    public AnneeInitializer(AnneeScolaireRepository repository, AnneeService anneeService, JdbcTemplate jdbc) {
        this.repository = repository;
        this.anneeService = anneeService;
        this.jdbc = jdbc;
    }

    @Override
    public void run(String... args) {
        TreeSet<String> utilisees = new TreeSet<>();
        for (String table : List.of("inscriptions", "notes", "bulletins")) {
            try {
                utilisees.addAll(jdbc.queryForList("SELECT DISTINCT annee_scolaire FROM " + table, String.class));
            } catch (Exception e) {
                // table absente sur une base neuve : rien à reprendre
            }
        }

        for (String libelle : utilisees) {
            if (libelle != null && FORMAT.matcher(libelle).matches() && repository.findByLibelle(libelle).isEmpty()) {
                repository.save(AnneeScolaire.parDefaut(libelle));
                log.info("Année scolaire {} créée à partir des données existantes.", libelle);
            }
        }

        if (repository.findFirstByCouranteTrue().isEmpty()) {
            String aujourdhui = AnneeService.libellePourDate(LocalDate.now());
            AnneeScolaire courante = repository.findByLibelle(aujourdhui)
                    .or(() -> repository.findAll().stream().max(Comparator.comparing(AnneeScolaire::getLibelle)))
                    .orElse(null);
            if (courante != null) {
                courante.setCourante(true);
                repository.save(courante);
            } else {
                anneeService.courante();
            }
        }
    }
}
