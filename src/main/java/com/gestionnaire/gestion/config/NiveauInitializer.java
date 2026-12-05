package com.gestionnaire.gestion.config;

import com.gestionnaire.gestion.entity.Classe;
import com.gestionnaire.gestion.entity.FraisScolarite;
import com.gestionnaire.gestion.repository.ClasseRepository;
import com.gestionnaire.gestion.repository.FraisScolariteRepository;
import com.gestionnaire.gestion.service.Niveaux;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

/** Au démarrage : corrige l'orthographe des niveaux déjà enregistrés (classes et frais de scolarité). */
@Component
@Order(10)
public class NiveauInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(NiveauInitializer.class);

    private final ClasseRepository classeRepository;
    private final FraisScolariteRepository fraisRepository;

    public NiveauInitializer(ClasseRepository classeRepository, FraisScolariteRepository fraisRepository) {
        this.classeRepository = classeRepository;
        this.fraisRepository = fraisRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        for (Classe c : classeRepository.findAll()) {
            String n = Niveaux.normaliser(c.getNiveau());
            if (!Objects.equals(n, c.getNiveau())) {
                log.info("Niveau de la classe {} : « {} » -> « {} »", c.getNom(), c.getNiveau(), n);
                c.setNiveau(n);
                classeRepository.save(c);
            }
        }
        for (FraisScolarite f : fraisRepository.findAll()) {
            String n = Niveaux.normaliser(f.getNiveau());
            if (Objects.equals(n, f.getNiveau())) {
                continue;
            }
            var doublon = fraisRepository.findByAnneeScolaireAndNiveau(f.getAnneeScolaire(), n);
            if (doublon.isPresent()) {
                log.warn("Frais {} « {} » supprimé : le niveau « {} » a déjà un montant ({}).",
                        f.getAnneeScolaire(), f.getNiveau(), n, doublon.get().getMontant());
                fraisRepository.delete(f);
            } else {
                log.info("Frais {} : niveau « {} » -> « {} »", f.getAnneeScolaire(), f.getNiveau(), n);
                f.setNiveau(n);
                fraisRepository.save(f);
            }
        }
    }
}
