package com.gestionnaire.gestion.service;

import com.gestionnaire.gestion.dto.FraisDtos.SituationEleve;
import com.gestionnaire.gestion.entity.AnneeScolaire;
import com.gestionnaire.gestion.entity.FraisScolarite;
import com.gestionnaire.gestion.entity.Inscription;
import com.gestionnaire.gestion.entity.Paiement;
import com.gestionnaire.gestion.repository.FraisScolariteRepository;
import com.gestionnaire.gestion.repository.InscriptionRepository;
import com.gestionnaire.gestion.repository.PaiementRepository;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Calcule ce que chaque élève inscrit doit, a payé et reste à payer pour une année. */
@Service
public class FraisService {

    public static final String A_JOUR = "A_JOUR";
    public static final String EN_RETARD = "EN_RETARD";
    public static final String SANS_TARIF = "SANS_TARIF";

    private final FraisScolariteRepository fraisRepository;
    private final InscriptionRepository inscriptionRepository;
    private final PaiementRepository paiementRepository;

    public FraisService(FraisScolariteRepository fraisRepository, InscriptionRepository inscriptionRepository,
                        PaiementRepository paiementRepository) {
        this.fraisRepository = fraisRepository;
        this.inscriptionRepository = inscriptionRepository;
        this.paiementRepository = paiementRepository;
    }

    public List<SituationEleve> situation(AnneeScolaire annee) {
        Map<String, Double> tarifParNiveau = fraisRepository.findByAnneeScolaire(annee.getLibelle()).stream()
                .collect(Collectors.toMap(f -> f.getNiveau().trim().toLowerCase(), FraisScolarite::getMontant, (a, b) -> a));

        Map<Long, Double> payeParEleve = paiementRepository.findAll().stream()
                .filter(p -> appartientA(p, annee))
                .collect(Collectors.groupingBy(p -> p.getEleve().getId(), Collectors.summingDouble(Paiement::getMontant)));

        return inscriptionRepository.findByAnneeScolaire(annee.getLibelle()).stream()
                .sorted(Comparator.comparing((Inscription i) -> i.getClasse().getNom()).thenComparing(i -> i.getEleve().getNom()))
                .map(i -> {
                    String niveau = i.getClasse().getNiveau();
                    Double attendu = tarifParNiveau.get(niveau == null ? "" : niveau.trim().toLowerCase());
                    double paye = payeParEleve.getOrDefault(i.getEleve().getId(), 0.0);
                    String statut = attendu == null ? SANS_TARIF : (paye >= attendu ? A_JOUR : EN_RETARD);
                    Double reste = attendu == null ? null : Math.max(0, attendu - paye);
                    return new SituationEleve(i.getEleve().getId(), i.getEleve().getPrenom() + " " + i.getEleve().getNom(),
                            i.getClasse().getNom(), niveau, attendu, paye, reste, statut);
                })
                .toList();
    }

    /** Un paiement compte pour l'année à laquelle il est rattaché, ou à défaut celle qui contient sa date. */
    public static boolean appartientA(Paiement p, AnneeScolaire annee) {
        if (p.getAnneeScolaire() != null) return p.getAnneeScolaire().equals(annee.getLibelle());
        return annee.contient(p.getDatePaiement());
    }
}
