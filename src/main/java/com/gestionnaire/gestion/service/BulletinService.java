package com.gestionnaire.gestion.service;

import com.gestionnaire.gestion.dto.BulletinDtos.BulletinInfos;
import com.gestionnaire.gestion.dto.BulletinDtos.LigneDecision;
import com.gestionnaire.gestion.dto.BulletinResponse;
import com.gestionnaire.gestion.dto.CompletBulletinRequest;
import com.gestionnaire.gestion.entity.*;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BulletinService {

    private final NoteRepository noteRepository;
    private final InscriptionRepository inscriptionRepository;
    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;
    private final BulletinRepository bulletinRepository;
    private final AbsenceRepository absenceRepository;
    private final CoefficientService coefficientService;
    private final AnneeService anneeService;

    public BulletinService(NoteRepository noteRepository, InscriptionRepository inscriptionRepository,
                           EleveRepository eleveRepository, EnseignantRepository enseignantRepository,
                           BulletinRepository bulletinRepository, AbsenceRepository absenceRepository,
                           CoefficientService coefficientService, AnneeService anneeService) {
        this.noteRepository = noteRepository;
        this.inscriptionRepository = inscriptionRepository;
        this.eleveRepository = eleveRepository;
        this.enseignantRepository = enseignantRepository;
        this.bulletinRepository = bulletinRepository;
        this.absenceRepository = absenceRepository;
        this.coefficientService = coefficientService;
        this.anneeService = anneeService;
    }

    // ------------------------------------------------------------------ calcul des notes

    public BulletinResponse genererBulletin(Long eleveId, String trimestre, String anneeScolaire) {
        if (eleveId == null || eleveId <= 0) {
            throw Erreurs.invalide("L'élève est invalide.");
        }
        List<String> sequences = sequences(trimestre);
        String annee = anneeService.libelle(anneeScolaire);

        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> Erreurs.introuvable("Élève introuvable."));
        Inscription inscription = inscriptionRepository.findByEleveIdAndAnneeScolaire(eleveId, annee)
                .orElseThrow(() -> Erreurs.introuvable(eleve.getPrenom() + " " + eleve.getNom()
                        + " n'est inscrit(e) dans aucune classe pour " + annee + "."));

        Classe classe = inscription.getClasse();
        CalculClasse calcul = calculerClasse(classe, sequences, annee);
        CoefficientService.Table coefficients = calcul.coefficients();

        List<BulletinResponse.LigneMatiere> lignes = new ArrayList<>();
        double totalPoints = 0;
        int totalCoefficients = 0;
        Map<Matiere, List<Double>> notesEleve = calcul.notesParEleve().getOrDefault(eleveId, Map.of());
        List<Matiere> matieresTriees = notesEleve.keySet().stream()
                .sorted(Comparator.comparing(Matiere::getNom, String.CASE_INSENSITIVE_ORDER)).toList();

        for (Matiere matiere : matieresTriees) {
            double moyenneMatiere = moyenne(notesEleve.get(matiere));
            int coefficient = coefficients.coefficient(classe.getId(), matiere);
            double total = moyenneMatiere * coefficient;
            totalPoints += total;
            totalCoefficients += coefficient;

            lignes.add(new BulletinResponse.LigneMatiere(
                    matiere.getNom(),
                    arrondir(moyenneMatiere),
                    coefficient,
                    arrondir(total),
                    arrondir(calcul.moyenneClasseParMatiere().getOrDefault(matiere.getId(), 0.0)),
                    appreciation(moyenneMatiere),
                    enseignant(coefficients.affectation(classe.getId(), matiere.getId()), matiere)
            ));
        }

        double moyenneGenerale = totalCoefficients > 0 ? totalPoints / totalCoefficients : 0.0;
        List<Double> moyennes = calcul.moyennesGenerales().values().stream()
                .filter(m -> m > 0).sorted(Comparator.reverseOrder()).toList();

        String professeurPrincipalNom = classe.getProfesseurPrincipal() != null
                ? classe.getProfesseurPrincipal().getPrenom() + " " + classe.getProfesseurPrincipal().getNom()
                : "—";

        return new BulletinResponse(
                eleve.getId(),
                eleve.getPrenom() + " " + eleve.getNom(),
                eleve.getMatricule(),
                eleve.getSexe(),
                eleve.getDateNaissance() != null ? eleve.getDateNaissance().toString() : "",
                eleve.getLieuNaissance(),
                classe.getNom(),
                calcul.inscriptions().size(),
                Boolean.TRUE.equals(inscription.getRedoublant()),
                professeurPrincipalNom,
                trimestre,
                annee,
                lignes,
                arrondir(totalPoints),
                totalCoefficients,
                arrondir(moyenneGenerale),
                rang(moyenneGenerale, moyennes),
                arrondir(moyennes.isEmpty() ? 0 : moyennes.get(0)),
                arrondir(moyennes.isEmpty() ? 0 : moyennes.get(moyennes.size() - 1)),
                arrondir(moyennes.stream().mapToDouble(Double::doubleValue).average().orElse(0.0))
        );
    }

    /** Moyennes et rangs de tous les élèves d'une classe, avec la décision déjà enregistrée. */
    public List<LigneDecision> decisions(Long classeId, String trimestre, String anneeScolaire) {
        List<String> sequences = sequences(trimestre);
        String annee = anneeService.libelle(anneeScolaire);
        List<Inscription> inscriptions = inscriptionRepository.findByClasseIdAndAnneeScolaire(classeId, annee);
        if (inscriptions.isEmpty()) return List.of();

        CalculClasse calcul = calculerClasse(inscriptions.get(0).getClasse(), sequences, annee);
        List<Double> moyennes = calcul.moyennesGenerales().values().stream()
                .filter(m -> m > 0).sorted(Comparator.reverseOrder()).toList();

        return inscriptions.stream()
                .sorted(Comparator.comparing((Inscription i) -> i.getEleve().getNom()).thenComparing(i -> i.getEleve().getPrenom()))
                .map(i -> {
                    double m = calcul.moyennesGenerales().getOrDefault(i.getEleve().getId(), 0.0);
                    String decision = bulletinRepository
                            .findFirstByEleveIdAndTrimestreAndAnneeScolaireOrderByIdDesc(i.getEleve().getId(), trimestre, annee)
                            .map(Bulletin::getDecision).orElse(null);
                    return new LigneDecision(i.getEleve().getId(), i.getEleve().getPrenom() + " " + i.getEleve().getNom(),
                            arrondir(m), m > 0 ? rang(m, moyennes) : null, Boolean.TRUE.equals(i.getRedoublant()), decision);
                })
                .toList();
    }

    // ------------------------------------------------------------------ infos du conseil de classe

    public BulletinInfos infos(Long eleveId, String trimestre, String anneeScolaire) {
        sequences(trimestre);
        AnneeScolaire annee = anneeService.resoudre(anneeScolaire);
        int[] releve = heuresAbsence(eleveId, trimestre, annee);
        return bulletinRepository.findFirstByEleveIdAndTrimestreAndAnneeScolaireOrderByIdDesc(eleveId, trimestre, annee.getLibelle())
                .map(b -> new BulletinInfos(b.getId(), eleveId, trimestre, annee.getLibelle(),
                        b.getAbsencesJustifiees(), b.getAbsencesNonJustifiees(), b.getRetards(),
                        b.getDiscipline(), b.getAppreciationGenerale(), b.getDecision(), releve[0], releve[1], true))
                .orElse(new BulletinInfos(null, eleveId, trimestre, annee.getLibelle(),
                        releve[0], releve[1], 0, null, null, null, releve[0], releve[1], false));
    }

    /** Crée ou met à jour les infos du bulletin (un seul bulletin par élève, trimestre et année). */
    @Transactional
    public Bulletin enregistrerInfos(CompletBulletinRequest request) {
        sequences(request.trimestre());
        AnneeScolaire annee = anneeService.resoudre(request.anneeScolaire());
        Eleve eleve = eleveRepository.findById(request.eleveId())
                .orElseThrow(() -> Erreurs.introuvable("Élève introuvable."));
        Bulletin bulletin = bulletinPour(eleve, request.trimestre(), annee.getLibelle());
        int[] releve = heuresAbsence(eleve.getId(), request.trimestre(), annee);

        bulletin.setAbsencesJustifiees(request.absencesJustifiees() != null ? request.absencesJustifiees() : releve[0]);
        bulletin.setAbsencesNonJustifiees(request.absencesNonJustifiees() != null ? request.absencesNonJustifiees() : releve[1]);
        bulletin.setRetards(request.retards() != null ? request.retards() : 0);
        bulletin.setDiscipline(request.discipline());
        bulletin.setAppreciationGenerale(request.appreciationGenerale());
        bulletin.setDecision(request.decision());
        return bulletinRepository.save(bulletin);
    }

    @Transactional
    public void enregistrerDecisions(Long classeId, String trimestre, String anneeScolaire, Map<Long, String> decisions) {
        sequences(trimestre);
        AnneeScolaire annee = anneeService.resoudre(anneeScolaire);
        Set<Long> inscrits = inscriptionRepository.findByClasseIdAndAnneeScolaire(classeId, annee.getLibelle()).stream()
                .map(i -> i.getEleve().getId()).collect(Collectors.toSet());
        for (var entry : decisions.entrySet()) {
            if (!inscrits.contains(entry.getKey())) {
                throw Erreurs.invalide("Un élève de la liste n'est pas inscrit dans cette classe.");
            }
            Eleve eleve = eleveRepository.findById(entry.getKey()).orElseThrow(() -> Erreurs.introuvable("Élève introuvable."));
            Bulletin bulletin = bulletinPour(eleve, trimestre, annee.getLibelle());
            if (bulletin.getId() == null) {
                int[] releve = heuresAbsence(eleve.getId(), trimestre, annee);
                bulletin.setAbsencesJustifiees(releve[0]);
                bulletin.setAbsencesNonJustifiees(releve[1]);
            }
            String decision = entry.getValue();
            bulletin.setDecision(decision == null || decision.isBlank() ? null : decision.trim());
            bulletinRepository.save(bulletin);
        }
    }

    /** Bulletin existant pour ce trimestre, ou nouveau bulletin (non enregistré) avec les absences relevées. */
    public Bulletin bulletinOuParDefaut(Eleve eleve, String trimestre, String anneeLibelle) {
        AnneeScolaire annee = anneeService.resoudre(anneeLibelle);
        Bulletin b = bulletinPour(eleve, trimestre, annee.getLibelle());
        if (b.getId() == null) {
            int[] releve = heuresAbsence(eleve.getId(), trimestre, annee);
            b.setAbsencesJustifiees(releve[0]);
            b.setAbsencesNonJustifiees(releve[1]);
        }
        return b;
    }

    private Bulletin bulletinPour(Eleve eleve, String trimestre, String annee) {
        return bulletinRepository.findFirstByEleveIdAndTrimestreAndAnneeScolaireOrderByIdDesc(eleve.getId(), trimestre, annee)
                .orElseGet(() -> new Bulletin(eleve, trimestre, annee));
    }

    /** Heures d'absence [justifiées, non justifiées] saisies pendant le trimestre. */
    private int[] heuresAbsence(Long eleveId, String trimestre, AnneeScolaire annee) {
        LocalDate du = annee.debutTrimestre(trimestre);
        LocalDate au = annee.finTrimestre(trimestre);
        int justifiees = 0, nonJustifiees = 0;
        for (Absence a : absenceRepository.findByEleveIdAndDateBetween(eleveId, du, au)) {
            if (Boolean.TRUE.equals(a.getJustifiee())) justifiees += a.getHeures();
            else nonJustifiees += a.getHeures();
        }
        return new int[]{justifiees, nonJustifiees};
    }

    // ------------------------------------------------------------------ outils

    private record CalculClasse(
            List<Inscription> inscriptions,
            Map<Long, Map<Matiere, List<Double>>> notesParEleve,
            Map<Long, Double> moyennesGenerales,
            Map<Long, Double> moyenneClasseParMatiere,
            CoefficientService.Table coefficients
    ) {}

    /** Charge en une fois les notes du trimestre de toute la classe et calcule les moyennes. */
    private CalculClasse calculerClasse(Classe classe, List<String> sequences, String annee) {
        List<Inscription> inscriptions = inscriptionRepository.findByClasseIdAndAnneeScolaire(classe.getId(), annee);
        Set<Long> eleves = inscriptions.stream().map(i -> i.getEleve().getId()).collect(Collectors.toSet());
        CoefficientService.Table coefficients = coefficientService.table();

        Map<Long, Map<Matiere, List<Double>>> notesParEleve = new HashMap<>();
        Map<Long, List<Double>> notesParMatiere = new HashMap<>();
        Map<Long, Matiere> matieres = new HashMap<>();
        for (Note n : noteRepository.findByAnneeScolaire(annee)) {
            if (n.getMatiere() == null || !eleves.contains(n.getEleve().getId()) || !sequences.contains(n.getSequence())) continue;
            Matiere m = matieres.computeIfAbsent(n.getMatiere().getId(), k -> n.getMatiere());
            notesParEleve.computeIfAbsent(n.getEleve().getId(), k -> new HashMap<>())
                    .computeIfAbsent(m, k -> new ArrayList<>()).add(n.getValeur());
            notesParMatiere.computeIfAbsent(m.getId(), k -> new ArrayList<>()).add(n.getValeur());
        }

        Map<Long, Double> moyennesGenerales = new HashMap<>();
        for (Long eleveId : eleves) {
            double points = 0;
            int coefs = 0;
            for (var e : notesParEleve.getOrDefault(eleveId, Map.of()).entrySet()) {
                int coef = coefficients.coefficient(classe.getId(), e.getKey());
                points += moyenne(e.getValue()) * coef;
                coefs += coef;
            }
            moyennesGenerales.put(eleveId, coefs > 0 ? points / coefs : 0.0);
        }

        Map<Long, Double> moyenneParMatiere = new HashMap<>();
        notesParMatiere.forEach((id, notes) -> moyenneParMatiere.put(id, moyenne(notes)));

        return new CalculClasse(inscriptions, notesParEleve, moyennesGenerales, moyenneParMatiere, coefficients);
    }

    /** Enseignant de la matière dans la classe ; à défaut, un enseignant dont la spécialité porte ce nom. */
    private String enseignant(AffectationMatiere affectation, Matiere matiere) {
        if (affectation != null && affectation.getEnseignant() != null) {
            return affectation.getEnseignant().getPrenom() + " " + affectation.getEnseignant().getNom();
        }
        return enseignantRepository.findAll().stream()
                .filter(e -> e.getMatiere() != null && e.getMatiere().equalsIgnoreCase(matiere.getNom()))
                .findFirst()
                .map(e -> e.getPrenom() + " " + e.getNom())
                .orElse("—");
    }

    private static List<String> sequences(String trimestre) {
        List<String> sequences = Sequences.PAR_TRIMESTRE.get(trimestre);
        if (sequences == null) throw Erreurs.invalide("Trimestre invalide : " + trimestre);
        return sequences;
    }

    private static int rang(double moyenne, List<Double> moyennesTriees) {
        int rang = 1;
        for (double m : moyennesTriees) if (m > moyenne + 1e-9) rang++;
        return rang;
    }

    private static double moyenne(List<Double> valeurs) {
        return valeurs == null ? 0.0 : valeurs.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
    }

    private String appreciation(double note) {
        if (note >= 16) return "Excellent";
        if (note >= 14) return "Très bien";
        if (note >= 12) return "Bien";
        if (note >= 10) return "Assez bien";
        if (note >= 8) return "Peut mieux faire";
        return "Insuffisant";
    }

    static double arrondir(double valeur) {
        return Math.round(valeur * 100.0) / 100.0;
    }
}
