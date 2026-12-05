package com.gestionnaire.gestion.service;

import com.gestionnaire.gestion.dto.FraisDtos.SituationEleve;
import com.gestionnaire.gestion.dto.dashboard.*;
import com.gestionnaire.gestion.entity.*;
import com.gestionnaire.gestion.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Indicateurs du tableau de bord, calculés sur l'année scolaire courante :
 * moyennes avec les coefficients de chaque classe, présence mesurée à partir des absences
 * saisies, recouvrement à partir des frais de scolarité définis par niveau.
 */
@Service
public class DashboardStatsService {

    private final InscriptionRepository inscriptionRepository;
    private final NoteRepository noteRepository;
    private final PaiementRepository paiementRepository;
    private final DepenseRepository depenseRepository;
    private final AbsenceRepository absenceRepository;
    private final CoefficientService coefficientService;
    private final AnneeService anneeService;
    private final FraisService fraisService;
    private final int heuresParJour;

    public DashboardStatsService(InscriptionRepository inscriptionRepository, NoteRepository noteRepository,
                                 PaiementRepository paiementRepository, DepenseRepository depenseRepository,
                                 AbsenceRepository absenceRepository, CoefficientService coefficientService,
                                 AnneeService anneeService, FraisService fraisService,
                                 @Value("${app.heures-par-jour:7}") int heuresParJour) {
        this.inscriptionRepository = inscriptionRepository;
        this.noteRepository = noteRepository;
        this.paiementRepository = paiementRepository;
        this.depenseRepository = depenseRepository;
        this.absenceRepository = absenceRepository;
        this.coefficientService = coefficientService;
        this.anneeService = anneeService;
        this.fraisService = fraisService;
        this.heuresParJour = heuresParJour;
    }

    public DashboardStats getStats(String period) {
        AnneeScolaire annee = anneeService.courante();
        List<Inscription> inscriptions = inscriptionRepository.findByAnneeScolaire(annee.getLibelle());
        Map<Long, Long> classeParEleve = inscriptions.stream()
                .collect(Collectors.toMap(i -> i.getEleve().getId(), i -> i.getClasse().getId(), (a, b) -> a));
        List<Note> notes = noteRepository.findByAnneeScolaire(annee.getLibelle());
        CoefficientService.Table coefficients = coefficientService.table();

        return new DashboardStats(
                calculerKpis(annee, inscriptions, notes, classeParEleve, coefficients),
                calculerDistribution(inscriptions),
                calculerEvolution(period, notes, classeParEleve, coefficients),
                calculerFinance(annee)
        );
    }

    private KpiData calculerKpis(AnneeScolaire annee, List<Inscription> inscriptions, List<Note> notes,
                                 Map<Long, Long> classeParEleve, CoefficientService.Table coefficients) {
        int effectif = inscriptions.size();
        Double tauxPresence = calculerTauxPresence(annee, effectif);
        int alertes = calculerAlertes(notes, classeParEleve, coefficients);

        return new KpiData(
                effectif,
                effectif + " élève(s) inscrit(s) en " + annee.getLibelle(),
                tauxPresence != null ? arrondir(tauxPresence) : 0.0,
                tauxPresence != null ? "Mesuré à partir des absences saisies" : "Aucun jour de classe écoulé",
                arrondir(moyennePonderee(notes, classeParEleve, coefficients)),
                "Avec les coefficients de chaque classe",
                alertes,
                "Élèves avec moyenne < 10/20 (trimestre en cours)"
        );
    }

    /** Moyenne pondérée : chaque note compte pour le coefficient de sa matière dans la classe de l'élève. */
    private double moyennePonderee(List<Note> notes, Map<Long, Long> classeParEleve, CoefficientService.Table coefficients) {
        double points = 0;
        int coefs = 0;
        for (Note n : notes) {
            int coef = coefficients.coefficient(classeParEleve.get(n.getEleve().getId()), n.getMatiere());
            points += n.getValeur() * coef;
            coefs += coef;
        }
        return coefs > 0 ? points / coefs : 0.0;
    }

    /**
     * Présence = 1 − heures d'absence / heures de cours prévues, sur les jours de classe (lundi–vendredi)
     * écoulés depuis le début de l'année. Null si aucun jour de classe n'est encore passé.
     */
    private Double calculerTauxPresence(AnneeScolaire annee, int effectif) {
        LocalDate fin = LocalDate.now().isAfter(annee.getDateFin()) ? annee.getDateFin() : LocalDate.now();
        long joursDeClasse = annee.getDateDebut().datesUntil(fin.plusDays(1))
                .filter(d -> d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY)
                .count();
        if (joursDeClasse == 0 || effectif == 0) return null;

        double heuresPrevues = (double) joursDeClasse * heuresParJour * effectif;
        double heuresAbsence = absenceRepository.findByAnneeScolaire(annee.getLibelle()).stream()
                .mapToInt(Absence::getHeures).sum();
        return Math.max(0, Math.min(100, 100.0 * (1 - heuresAbsence / heuresPrevues)));
    }

    /** Élèves dont la moyenne du trimestre en cours est sous 10. */
    private int calculerAlertes(List<Note> notes, Map<Long, Long> classeParEleve, CoefficientService.Table coefficients) {
        AnneeScolaire annee = anneeService.courante();
        String trimestre = Optional.ofNullable(annee.trimestreDe(LocalDate.now())).orElse("Trimestre 1");
        List<String> sequences = Sequences.PAR_TRIMESTRE.get(trimestre);

        Map<Long, List<Note>> parEleve = notes.stream()
                .filter(n -> sequences.contains(n.getSequence()))
                .collect(Collectors.groupingBy(n -> n.getEleve().getId()));

        int count = 0;
        for (var entry : parEleve.entrySet()) {
            Long classeId = classeParEleve.get(entry.getKey());
            Map<Matiere, List<Double>> parMatiere = new HashMap<>();
            Map<Long, Matiere> uniques = new HashMap<>();
            for (Note n : entry.getValue()) {
                Matiere m = uniques.computeIfAbsent(n.getMatiere().getId(), k -> n.getMatiere());
                parMatiere.computeIfAbsent(m, k -> new ArrayList<>()).add(n.getValeur());
            }
            double points = 0;
            int coefs = 0;
            for (var e : parMatiere.entrySet()) {
                int coef = coefficients.coefficient(classeId, e.getKey());
                points += e.getValue().stream().mapToDouble(Double::doubleValue).average().orElse(0) * coef;
                coefs += coef;
            }
            if (coefs > 0 && points / coefs < 10) count++;
        }
        return count;
    }

    private DistributionData calculerDistribution(List<Inscription> inscriptions) {
        Map<String, Long> parClasse = inscriptions.stream()
                .collect(Collectors.groupingBy(i -> i.getClasse().getNom(), TreeMap::new, Collectors.counting()));
        List<String> labels = new ArrayList<>(parClasse.keySet());
        List<Integer> counts = labels.stream().map(l -> parClasse.get(l).intValue()).toList();
        return new DistributionData(labels, counts);
    }

    private EvolutionData calculerEvolution(String period, List<Note> notes, Map<Long, Long> classeParEleve,
                                            CoefficientService.Table coefficients) {
        List<String> trimestres = "semestre".equals(period) ? Sequences.TRIMESTRES.subList(0, 2) : Sequences.TRIMESTRES;
        List<Double> points = new ArrayList<>();
        for (String trimestre : trimestres) {
            List<String> sequences = Sequences.PAR_TRIMESTRE.get(trimestre);
            List<Note> duTrimestre = notes.stream().filter(n -> sequences.contains(n.getSequence())).toList();
            points.add(arrondir(moyennePonderee(duTrimestre, classeParEleve, coefficients)));
        }
        return new EvolutionData(trimestres, List.of(new EvolutionSeries("Moyenne générale", points)));
    }

    private FinanceData calculerFinance(AnneeScolaire annee) {
        YearMonth mois = YearMonth.now();
        LocalDate debut = mois.atDay(1);
        LocalDate fin = mois.atEndOfMonth();

        double encaisseMois = paiementRepository.findAll().stream()
                .filter(p -> !p.getDatePaiement().isBefore(debut) && !p.getDatePaiement().isAfter(fin))
                .mapToDouble(Paiement::getMontant).sum();
        double depensesMois = depenseRepository.findAll().stream()
                .filter(d -> !d.getDateDepense().isBefore(debut) && !d.getDateDepense().isAfter(fin))
                .mapToDouble(Depense::getMontant).sum();

        List<SituationEleve> situation = fraisService.situation(annee);
        List<SituationEleve> avecTarif = situation.stream()
                .filter(s -> !FraisService.SANS_TARIF.equals(s.statut())).toList();
        int aJour = (int) avecTarif.stream().filter(s -> FraisService.A_JOUR.equals(s.statut())).count();
        int enRetard = avecTarif.size() - aJour;

        // Taux de recouvrement = montant encaissé / montant attendu, sur les élèves dont le niveau a un tarif.
        double attendu = avecTarif.stream().mapToDouble(SituationEleve::attendu).sum();
        double encaisse = avecTarif.stream().mapToDouble(s -> Math.min(s.paye(), s.attendu())).sum();
        double taux = attendu > 0 ? 100.0 * encaisse / attendu : 0.0;

        return new FinanceData(arrondir(encaisseMois), arrondir(depensesMois), arrondir(encaisseMois - depensesMois),
                arrondir(taux), aJour, enRetard);
    }

    private double arrondir(double valeur) {
        return Math.round(valeur * 100.0) / 100.0;
    }
}
