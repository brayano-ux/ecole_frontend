package com.gestionnaire.gestion.service;

import com.gestionnaire.gestion.dto.dashboard.*;
import com.gestionnaire.gestion.entity.*;
import com.gestionnaire.gestion.repository.*;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DashboardStatsService {

    private final EleveRepository eleveRepository;
    private final InscriptionRepository inscriptionRepository;
    private final NoteRepository noteRepository;
    private final BulletinRepository bulletinRepository;
    private final PaiementRepository paiementRepository;
    private final DepenseRepository depenseRepository;

    private static final String ANNEE_ACTUELLE = "2026-2027";
    private static final List<String> TRIMESTRES = List.of("Trimestre 1", "Trimestre 2", "Trimestre 3");

    // Montant attendu par élève et par année, pour calculer le taux de recouvrement.
    // À terme, ce montant devrait venir des paramètres de l'école plutôt que d'être codé en dur.
    private static final double FRAIS_SCOLARITE_ATTENDU = 150000.0;

    public DashboardStatsService(
            EleveRepository eleveRepository,
            InscriptionRepository inscriptionRepository,
            NoteRepository noteRepository,
            BulletinRepository bulletinRepository,
            PaiementRepository paiementRepository,
            DepenseRepository depenseRepository
    ) {
        this.eleveRepository = eleveRepository;
        this.inscriptionRepository = inscriptionRepository;
        this.noteRepository = noteRepository;
        this.bulletinRepository = bulletinRepository;
        this.paiementRepository = paiementRepository;
        this.depenseRepository = depenseRepository;
    }

    public DashboardStats getStats(String period) {
        return new DashboardStats(
                calculerKpis(),
                calculerDistribution(),
                calculerEvolution(period),
                calculerFinance()
        );
    }

    private KpiData calculerKpis() {
        int totalEleves = (int) eleveRepository.count();
        double moyenneGenerale = calculerMoyenneGeneraleEtablissement();
        double tauxPresence = calculerTauxPresence();
        int alertes = calculerAlertes();

        return new KpiData(
                totalEleves,
                totalEleves + " élève(s) au total",
                arrondir(tauxPresence),
                "Basé sur les bulletins générés",
                arrondir(moyenneGenerale),
                "Toutes matières confondues",
                alertes,
                "Élèves avec moyenne < 10/20"
        );
    }
    private static final Map<String, List<String>> SEQUENCES_PAR_TRIMESTRE = Map.of(
            "Trimestre 1", List.of("Séquence 1", "Séquence 2"),
            "Trimestre 2", List.of("Séquence 3", "Séquence 4"),
            "Trimestre 3", List.of("Séquence 5")
    );
    private double calculerMoyenneGeneraleEtablissement() {
        List<Note> toutesLesNotes = noteRepository.findAll();
        if (toutesLesNotes.isEmpty()) return 0.0;

        double totalPoints = 0;
        int totalCoef = 0;
        for (Note n : toutesLesNotes) {
            totalPoints += n.getValeur() * n.getMatiere().getCoefficient();
            totalCoef += n.getMatiere().getCoefficient();
        }
        return totalCoef > 0 ? totalPoints / totalCoef : 0.0;
    }

    private double calculerTauxPresence() {
        List<Bulletin> bulletins = bulletinRepository.findAll();
        if (bulletins.isEmpty()) return 0.0;

        double totalHeuresEstimees = bulletins.size() * 90.0;
        double totalAbsencesNonJustifiees = bulletins.stream()
                .mapToInt(b -> b.getAbsencesNonJustifiees() != null ? b.getAbsencesNonJustifiees() : 0)
                .sum();

        double taux = 100.0 * (1 - (totalAbsencesNonJustifiees / totalHeuresEstimees));
        return Math.max(0, Math.min(100, taux));
    }

    private int calculerAlertes() {
        List<Eleve> eleves = eleveRepository.findAll();
        int count = 0;
        for (Eleve e : eleves) {
            List<Note> notes = noteRepository.findByEleveIdAndSequenceInAndAnneeScolaire(
                    e.getId(), List.of("Séquence 1", "Séquence 2"), ANNEE_ACTUELLE
            );
            if (notes.isEmpty()) continue;

            double totalPoints = 0;
            int totalCoef = 0;
            for (Note n : notes) {
                totalPoints += n.getValeur() * n.getMatiere().getCoefficient();
                totalCoef += n.getMatiere().getCoefficient();
            }
            double moyenne = totalCoef > 0 ? totalPoints / totalCoef : 0.0;
            if (moyenne < 10) count++;
        }
        return count;
    }

    private DistributionData calculerDistribution() {
        List<Inscription> inscriptions = inscriptionRepository.findByAnneeScolaire(ANNEE_ACTUELLE);

        Map<String, Long> parClasse = inscriptions.stream()
                .collect(Collectors.groupingBy(i -> i.getClasse().getNom(), Collectors.counting()));

        List<String> labels = new ArrayList<>(parClasse.keySet());
        List<Integer> counts = labels.stream()
                .map(label -> parClasse.get(label).intValue())
                .toList();

        return new DistributionData(labels, counts);
    }

    private EvolutionData calculerEvolution(String period) {
        List<String> trimestresAffiches = "semestre".equals(period)
                ? TRIMESTRES.subList(0, 2)
                : TRIMESTRES;

        List<Double> points = new ArrayList<>();
        for (String trimestre : trimestresAffiches) {
            List<String> sequencesDuTrimestre = SEQUENCES_PAR_TRIMESTRE.get(trimestre);
            List<Note> notes = noteRepository.findAll().stream()
                    .filter(n -> sequencesDuTrimestre.contains(n.getSequence()) && n.getAnneeScolaire().equals(ANNEE_ACTUELLE))
                    .toList();

            if (notes.isEmpty()) {
                points.add(0.0);
                continue;
            }

            double totalPoints = 0;
            int totalCoef = 0;
            for (Note n : notes) {
                totalPoints += n.getValeur() * n.getMatiere().getCoefficient();
                totalCoef += n.getMatiere().getCoefficient();
            }
            points.add(arrondir(totalCoef > 0 ? totalPoints / totalCoef : 0.0));
        }

        EvolutionSeries serie = new EvolutionSeries("Moyenne générale", points);
        return new EvolutionData(trimestresAffiches, List.of(serie));
    }

    private FinanceData calculerFinance() {
        YearMonth moisActuel = YearMonth.now();
        LocalDate debutMois = moisActuel.atDay(1);
        LocalDate finMois = moisActuel.atEndOfMonth();

        List<Paiement> paiementsDuMois = paiementRepository.findAll().stream()
                .filter(p -> !p.getDatePaiement().isBefore(debutMois) && !p.getDatePaiement().isAfter(finMois))
                .toList();

        double totalEncaisseMois = paiementsDuMois.stream()
                .mapToDouble(Paiement::getMontant)
                .sum();

        List<Depense> depensesDuMois = depenseRepository.findAll().stream()
                .filter(d -> !d.getDateDepense().isBefore(debutMois) && !d.getDateDepense().isAfter(finMois))
                .toList();

        double totalDepensesMois = depensesDuMois.stream()
                .mapToDouble(Depense::getMontant)
                .sum();

        // Taux de recouvrement : combien d'élèves ont payé au moins le montant attendu cette année
        List<Eleve> tousLesEleves = eleveRepository.findAll();
        List<Paiement> tousLesPaiements = paiementRepository.findAll();

        Map<Long, Double> totalPayeParEleve = tousLesPaiements.stream()
                .collect(Collectors.groupingBy(
                        p -> p.getEleve().getId(),
                        Collectors.summingDouble(Paiement::getMontant)
                ));

        int elevesAJour = 0;
        int elevesEnRetard = 0;
        for (Eleve e : tousLesEleves) {
            double paye = totalPayeParEleve.getOrDefault(e.getId(), 0.0);
            if (paye >= FRAIS_SCOLARITE_ATTENDU) {
                elevesAJour++;
            } else {
                elevesEnRetard++;
            }
        }

        double tauxRecouvrement = tousLesEleves.isEmpty()
                ? 0.0
                : 100.0 * elevesAJour / tousLesEleves.size();

        return new FinanceData(
                arrondir(totalEncaisseMois),
                arrondir(totalDepensesMois),
                arrondir(totalEncaisseMois - totalDepensesMois),
                arrondir(tauxRecouvrement),
                elevesAJour,
                elevesEnRetard
        );
    }

    private double arrondir(double valeur) {
        return Math.round(valeur * 100.0) / 100.0;
    }
}