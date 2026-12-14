package com.gestionnaire.gestion.service;

import com.gestionnaire.gestion.dto.BulletinDtos.BulletinInfos;
import com.gestionnaire.gestion.dto.BulletinDtos.LigneDecision;
import com.gestionnaire.gestion.dto.BulletinResponse;
import com.gestionnaire.gestion.dto.BulletinResponse.*;
import com.gestionnaire.gestion.dto.CompletBulletinRequest;
import com.gestionnaire.gestion.entity.*;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Calcul des bulletins par période :
 *  - Séquence N : la note de la séquence ;
 *  - Trimestre N : moyenne des deux séquences du trimestre (une colonne par séquence) ;
 *  - Annuel : moyenne des trois trimestres (une colonne par trimestre).
 * Pour chaque matière : moyenne × coefficient de la classe, rang, moyennes min/max de la classe, cote.
 */
@Service
public class BulletinService {

    public static final String ANNUEL = "Annuel";

    /** Ordre et libellés des groupes de matières sur le bulletin. */
    public static final Map<String, String> GROUPES = new LinkedHashMap<>();
    static {
        GROUPES.put("LITTERAIRE", "MATIÈRES LITTÉRAIRES");
        GROUPES.put("GENERAL", "MATIÈRES D'ENSEIGNEMENT GÉNÉRAL");
        GROUPES.put("SCIENTIFIQUE", "MATIÈRES SCIENTIFIQUES");
        GROUPES.put("TECHNIQUE", "MATIÈRES D'ENSEIGNEMENT TECHNIQUE");
        GROUPES.put("PROFESSIONNEL", "MATIÈRES PROFESSIONNELLES");
        GROUPES.put("COMPLEMENTAIRE", "MATIÈRES COMPLÉMENTAIRES");
        GROUPES.put("DIVERS", "MATIÈRES DIVERSES");
    }

    /** Groupes du bulletin de l'enseignement technique. */
    public static final Map<String, String> GROUPES_TECHNIQUES = new LinkedHashMap<>();
    static {
        GROUPES_TECHNIQUES.put("GENERAL", "MATIÈRES ENSEIGNEMENT GÉNÉRAL");
        GROUPES_TECHNIQUES.put("PROFESSIONNEL", "MATIÈRES ENSEIGNEMENT PROFESSIONNEL");
        GROUPES_TECHNIQUES.put("DIVERS", "MATIÈRES ENSEIGNEMENT DIVERS");
    }

    /** Littéraires et scientifiques = enseignement général ; complémentaires = divers. */
    public static String groupeTechnique(String groupe) {
        if ("LITTERAIRE".equals(groupe) || "GENERAL".equals(groupe) || "SCIENTIFIQUE".equals(groupe)) return "GENERAL";
        if ("PROFESSIONNEL".equals(groupe) || "TECHNIQUE".equals(groupe)) return "PROFESSIONNEL";
        return "DIVERS";
    }

    /**
     * Calculs de classe déjà faits, réutilisés pendant une même demande
     * (rappels des périodes, bulletins de toute une classe).
     */
    public static final class Cache {
        private final Map<String, CalculClasse> calculs = new HashMap<>();
        private final Map<String, List<Note>> notes = new HashMap<>();
    }

    private final NoteRepository noteRepository;
    private final InscriptionRepository inscriptionRepository;
    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;
    private final BulletinRepository bulletinRepository;
    private final AbsenceRepository absenceRepository;
    private final CoefficientService coefficientService;
    private final AnneeService anneeService;
    private final EtablissementRepository etablissementRepository;
    private final AffectationMatiereRepository affectationRepository;
    private final PhotoEleveRepository photoRepository;

    public BulletinService(NoteRepository noteRepository, InscriptionRepository inscriptionRepository,
                           EleveRepository eleveRepository, EnseignantRepository enseignantRepository,
                           BulletinRepository bulletinRepository, AbsenceRepository absenceRepository,
                           CoefficientService coefficientService, AnneeService anneeService,
                           EtablissementRepository etablissementRepository,
                           AffectationMatiereRepository affectationRepository,
                           PhotoEleveRepository photoRepository) {
        this.affectationRepository = affectationRepository;
        this.photoRepository = photoRepository;
        this.noteRepository = noteRepository;
        this.inscriptionRepository = inscriptionRepository;
        this.eleveRepository = eleveRepository;
        this.enseignantRepository = enseignantRepository;
        this.bulletinRepository = bulletinRepository;
        this.absenceRepository = absenceRepository;
        this.coefficientService = coefficientService;
        this.anneeService = anneeService;
        this.etablissementRepository = etablissementRepository;
    }

    // ------------------------------------------------------------------ périodes

    /** Colonnes de notes d'une période : chaque colonne regroupe une ou plusieurs séquences. */
    private record Colonne(String libelle, List<String> sequences) {}

    private static List<Colonne> colonnes(String periode) {
        if (ANNUEL.equals(periode)) {
            return Sequences.TRIMESTRES.stream()
                    .map(t -> new Colonne(t.replace("Trimestre", "Trim."), Sequences.PAR_TRIMESTRE.get(t)))
                    .toList();
        }
        List<String> sequences = Sequences.sequencesDe(periode);
        if (sequences == null) {
            throw Erreurs.invalide("Période invalide : " + periode + " (choisissez une séquence, un trimestre ou l'année).");
        }
        return sequences.stream().map(s -> new Colonne(s.replace("Séquence", "Séq."), List.of(s))).toList();
    }

    private static List<String> toutesSequences(List<Colonne> colonnes) {
        return colonnes.stream().flatMap(c -> c.sequences().stream()).toList();
    }

    private static String titre(String periode) {
        if (ANNUEL.equals(periode)) return "BULLETIN DE NOTES ANNUEL";
        if (Sequences.estTrimestre(periode)) {
            String n = periode.substring(periode.length() - 1);
            return "BULLETIN DE NOTES DU " + n + ("1".equals(n) ? "er" : "e") + " TRIMESTRE";
        }
        String n = periode.substring(periode.length() - 1);
        return "BULLETIN DE NOTES DE LA " + n + ("1".equals(n) ? "re" : "e") + " SÉQUENCE";
    }

    /** Sous-périodes rappelées en bas du bulletin. */
    private static List<String> sousPeriodes(String periode) {
        if (ANNUEL.equals(periode)) return Sequences.TRIMESTRES;
        if (Sequences.estTrimestre(periode)) return Sequences.PAR_TRIMESTRE.get(periode);
        return List.of();
    }

    // ------------------------------------------------------------------ calcul des notes

    public BulletinResponse genererBulletin(Long eleveId, String periode, String anneeScolaire) {
        return genererBulletin(eleveId, periode, anneeScolaire, new Cache());
    }

    /** Variante qui partage les calculs de classe entre plusieurs bulletins (bulletins de toute une classe). */
    public BulletinResponse genererBulletin(Long eleveId, String periode, String anneeScolaire, Cache cache) {
        if (eleveId == null || eleveId <= 0) {
            throw Erreurs.invalide("L'élève est invalide.");
        }
        List<Colonne> colonnes = colonnes(periode);
        String annee = anneeService.libelle(anneeScolaire);

        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> Erreurs.introuvable("Élève introuvable."));
        Inscription inscription = inscriptionRepository.findByEleveIdAndAnneeScolaire(eleveId, annee)
                .orElseThrow(() -> Erreurs.introuvable(eleve.getPrenom() + " " + eleve.getNom()
                        + " n'est inscrit(e) dans aucune classe pour " + annee + "."));

        Classe classe = inscription.getClasse();
        CalculClasse calcul = calculerClasse(classe, colonnes, annee, cache);
        CoefficientService.Table coefficients = calcul.coefficients();
        Map<Long, ResultatMatiere> resultats = calcul.parEleve().getOrDefault(eleveId, Map.of());

        // Matières de la classe jamais évaluées : affichées « Non évalué », hors totaux.
        // (Une matière évaluée mais non composée par l'élève est dans resultats : « / », coefficient compté.)
        Map<Long, Matiere> sansNote = new HashMap<>();
        for (AffectationMatiere a : affectationRepository.findByClasseId(classe.getId())) {
            if (a.getMatiere() != null) sansNote.putIfAbsent(a.getMatiere().getId(), a.getMatiere());
        }
        sansNote.putAll(calcul.matieres());
        resultats.keySet().forEach(sansNote::remove);

        // Lignes, dans l'ordre des groupes puis des noms
        List<LigneMatiere> lignes = new ArrayList<>();
        List<SousTotal> groupes = new ArrayList<>();
        Map<String, double[]> techniques = new HashMap<>(); // groupe technique -> [points, coefs]
        double totalPoints = 0;
        int totalCoefficients = 0;
        for (var groupe : GROUPES.entrySet()) {
            List<ResultatMatiere> duGroupe = resultats.values().stream()
                    .filter(r -> groupe.getKey().equals(groupeDe(r.matiere())))
                    .toList();
            List<Matiere> absentes = sansNote.values().stream()
                    .filter(m -> groupe.getKey().equals(groupeDe(m)))
                    .toList();
            if (duGroupe.isEmpty() && absentes.isEmpty()) continue;
            List<Object> entrees = new ArrayList<>(duGroupe);
            entrees.addAll(absentes);
            entrees.sort(Comparator.comparing(o -> o instanceof ResultatMatiere r ? r.matiere().getNom() : ((Matiere) o).getNom(),
                    String.CASE_INSENSITIVE_ORDER));
            double points = 0;
            int coefs = 0;
            for (Object entree : entrees) {
                if (entree instanceof Matiere m) {
                    AffectationMatiere affectation = coefficients.affectation(classe.getId(), m.getId());
                    StatMatiere stat = calcul.statsMatieres().get(m.getId());
                    List<Double> vides = new ArrayList<>(Collections.nCopies(colonnes.size(), (Double) null));
                    lignes.add(new LigneMatiere(m.getNom(), groupe.getKey(), enseignant(affectation, m),
                            affectation != null ? affectation.getCompetence() : null,
                            vides, null, coefficients.coefficient(classe.getId(), m), null, null,
                            stat != null ? arrondir(stat.min()) : null,
                            stat != null ? arrondir(stat.max()) : null,
                            stat != null ? arrondir(stat.moyenne()) : null,
                            null, null, stat != null ? "Absent" : "Non évalué"));
                    continue;
                }
                ResultatMatiere r = (ResultatMatiere) entree;
                Matiere m = r.matiere();
                AffectationMatiere affectation = coefficients.affectation(classe.getId(), m.getId());
                StatMatiere stat = calcul.statsMatieres().get(m.getId());
                double[] t = techniques.computeIfAbsent(groupeTechnique(groupe.getKey()), k -> new double[2]);
                t[0] += r.moyenne() * r.coefficient();
                t[1] += r.coefficient();
                if (!r.compose()) {
                    // Non composée : « / » à la place des notes, 0 point, mais le coefficient compte
                    lignes.add(new LigneMatiere(m.getNom(), groupe.getKey(), enseignant(affectation, m),
                            affectation != null ? affectation.getCompetence() : null,
                            new ArrayList<>(Collections.nCopies(colonnes.size(), (Double) null)), null, r.coefficient(), 0.0, null,
                            stat != null ? arrondir(stat.min()) : null,
                            stat != null ? arrondir(stat.max()) : null,
                            stat != null ? arrondir(stat.moyenne()) : null,
                            null, null, "Non composé"));
                    coefs += r.coefficient();
                    continue;
                }
                lignes.add(new LigneMatiere(
                        m.getNom(),
                        groupe.getKey(),
                        enseignant(affectation, m),
                        affectation != null ? affectation.getCompetence() : null,
                        r.colonnes().stream().map(v -> v == null ? null : arrondir(v)).toList(),
                        arrondir(r.moyenne()),
                        r.coefficient(),
                        arrondir(r.moyenne() * r.coefficient()),
                        rang(r.moyenne(), stat.moyennes()),
                        arrondir(stat.min()),
                        arrondir(stat.max()),
                        arrondir(stat.moyenne()),
                        cote(r.moyenne()),
                        observation(r.moyenne()),
                        appreciation(r.moyenne())
                ));
                points += r.moyenne() * r.coefficient();
                coefs += r.coefficient();
            }
            if (coefs == 0) continue;
            double moyenneGroupe = points / coefs;
            groupes.add(sousTotal(groupe.getKey(), groupe.getValue(), coefs, points,
                    calcul.moyennesGroupes().getOrDefault(groupe.getKey(), List.of())));
            totalPoints += points;
            totalCoefficients += coefs;
        }

        List<SousTotal> groupesTechniques = new ArrayList<>();
        for (var groupe : GROUPES_TECHNIQUES.entrySet()) {
            double[] t = techniques.get(groupe.getKey());
            if (t == null || t[1] == 0) continue;
            groupesTechniques.add(sousTotal(groupe.getKey(), groupe.getValue(), (int) t[1], t[0],
                    calcul.moyennesGroupes().getOrDefault(TECH + groupe.getKey(), List.of())));
        }

        double moyenneGenerale = totalCoefficients > 0 ? totalPoints / totalCoefficients : 0.0;
        List<Double> moyennes = calcul.moyennesClasse();
        Etablissement etab = etablissement();

        List<Rappel> rappels = new ArrayList<>();
        for (String sous : sousPeriodes(periode)) rappels.add(rappel(classe, sous, eleveId, annee, cache));
        List<Rappel> rappelsTrimestres = new ArrayList<>();
        for (String t : Sequences.TRIMESTRES) rappelsTrimestres.add(rappel(classe, t, eleveId, annee, cache));
        String photo = photoRepository.findById(eleveId).map(PhotoEleve::getImage).orElse(null);

        String professeurPrincipalNom = classe.getProfesseurPrincipal() != null
                ? classe.getProfesseurPrincipal().getPrenom() + " " + classe.getProfesseurPrincipal().getNom()
                : "—";
        long reussis = moyennes.stream().filter(m -> m >= 10).count();

        return new BulletinResponse(
                eleve.getId(),
                eleve.getNom() + " " + eleve.getPrenom(),
                eleve.getMatricule(),
                eleve.getSexe(),
                eleve.getDateNaissance() != null ? eleve.getDateNaissance().toString() : "",
                eleve.getLieuNaissance(),
                eleve.getNomParent(),
                eleve.getTelephoneParent(),
                classe.getNom(),
                calcul.inscriptions().size(),
                Boolean.TRUE.equals(inscription.getRedoublant()),
                professeurPrincipalNom,
                periode,
                titre(periode),
                annee,
                colonnes.stream().map(Colonne::libelle).toList(),
                toutesSequences(colonnes),
                lignes,
                groupes,
                arrondir(totalPoints),
                totalCoefficients,
                arrondir(moyenneGenerale),
                totalCoefficients > 0 ? rang(moyenneGenerale, moyennes) : null,
                arrondir(moyennes.isEmpty() ? 0 : moyennes.get(0)),
                arrondir(moyennes.isEmpty() ? 0 : moyennes.get(moyennes.size() - 1)),
                arrondir(moyennes.stream().mapToDouble(Double::doubleValue).average().orElse(0.0)),
                moyennes.isEmpty() ? 0.0 : arrondir(100.0 * reussis / moyennes.size()),
                appreciationMoyenne(moyenneGenerale),
                cote(moyenneGenerale),
                observation(moyenneGenerale),
                totalCoefficients > 0 ? merites(moyenneGenerale, etab) : new Merites(false, false, false, false, false),
                rappels,
                (int) reussis,
                groupesTechniques,
                rappelsTrimestres,
                photo
        );
    }

    private Rappel rappel(Classe classe, String periode, Long eleveId, String annee, Cache cache) {
        CalculClasse c = calculerClasse(classe, colonnes(periode), annee, cache);
        Double m = c.moyennesGenerales().get(eleveId);
        return new Rappel(periode, m != null && m > 0 ? arrondir(m) : null,
                m != null && m > 0 ? rang(m, c.moyennesClasse()) : null);
    }

    /** Sous-total d'un groupe, avec rang et statistiques de la classe (moyennes de groupe triées décroissantes). */
    private static SousTotal sousTotal(String groupe, String libelle, int coefs, double points, List<Double> classe) {
        double moyenne = coefs > 0 ? points / coefs : 0.0;
        return new SousTotal(groupe, libelle, coefs, arrondir(points), arrondir(moyenne), rang(moyenne, classe),
                classe.isEmpty() ? null : arrondir(moyenne(classe)),
                classe.isEmpty() ? null : arrondir(classe.get(classe.size() - 1)),
                classe.isEmpty() ? null : arrondir(classe.get(0)));
    }

    /** Moyennes et rangs de tous les élèves d'une classe, avec la décision déjà enregistrée. */
    public List<LigneDecision> decisions(Long classeId, String periode, String anneeScolaire) {
        List<Colonne> colonnes = colonnes(periode);
        String annee = anneeService.libelle(anneeScolaire);
        List<Inscription> inscriptions = inscriptionRepository.findByClasseIdAndAnneeScolaire(classeId, annee);
        if (inscriptions.isEmpty()) return List.of();

        CalculClasse calcul = calculerClasse(inscriptions.get(0).getClasse(), colonnes, annee, new Cache());
        List<Double> moyennes = calcul.moyennesClasse();

        return inscriptions.stream()
                .sorted(Comparator.comparing((Inscription i) -> i.getEleve().getNom()).thenComparing(i -> i.getEleve().getPrenom()))
                .map(i -> {
                    double m = calcul.moyennesGenerales().getOrDefault(i.getEleve().getId(), 0.0);
                    String decision = bulletinRepository
                            .findFirstByEleveIdAndTrimestreAndAnneeScolaireOrderByIdDesc(i.getEleve().getId(), periode, annee)
                            .map(Bulletin::getDecision).orElse(null);
                    return new LigneDecision(i.getEleve().getId(), i.getEleve().getPrenom() + " " + i.getEleve().getNom(),
                            arrondir(m), m > 0 ? rang(m, moyennes) : null, Boolean.TRUE.equals(i.getRedoublant()), decision);
                })
                .toList();
    }

    // ------------------------------------------------------------------ infos du conseil de classe

    public BulletinInfos infos(Long eleveId, String periode, String anneeScolaire) {
        colonnes(periode);
        AnneeScolaire annee = anneeService.resoudre(anneeScolaire);
        int[] releve = heuresAbsence(eleveId, periode, annee);
        return bulletinRepository.findFirstByEleveIdAndTrimestreAndAnneeScolaireOrderByIdDesc(eleveId, periode, annee.getLibelle())
                .map(b -> new BulletinInfos(b.getId(), eleveId, periode, annee.getLibelle(),
                        b.getAbsencesJustifiees(), b.getAbsencesNonJustifiees(), b.getRetards(),
                        b.getDiscipline(), b.getAppreciationGenerale(),
                        decisionOuAnnuelle(b.getDecision(), eleveId, periode, annee.getLibelle()),
                        releve[0], releve[1], true,
                        b.getExclusionJours(), b.getConsignesHeures(),
                        Boolean.TRUE.equals(b.getAvertissementConduite()), Boolean.TRUE.equals(b.getBlameConduite()),
                        Boolean.TRUE.equals(b.getExclusionDefinitive())))
                .orElse(new BulletinInfos(null, eleveId, periode, annee.getLibelle(),
                        releve[0], releve[1], 0, null, null,
                        decisionOuAnnuelle(null, eleveId, periode, annee.getLibelle()),
                        releve[0], releve[1], false, 0, 0, false, false, false));
    }

    /** Crée ou met à jour les infos du bulletin (un seul bulletin par élève, période et année). */
    @Transactional
    public Bulletin enregistrerInfos(CompletBulletinRequest request) {
        colonnes(request.trimestre());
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
        bulletin.setExclusionJours(request.exclusionJours() != null ? request.exclusionJours() : 0);
        bulletin.setConsignesHeures(request.consignesHeures() != null ? request.consignesHeures() : 0);
        bulletin.setAvertissementConduite(Boolean.TRUE.equals(request.avertissementConduite()));
        bulletin.setBlameConduite(Boolean.TRUE.equals(request.blameConduite()));
        bulletin.setExclusionDefinitive(Boolean.TRUE.equals(request.exclusionDefinitive()));
        return bulletinRepository.save(bulletin);
    }

    @Transactional
    public void enregistrerDecisions(Long classeId, String trimestre, String anneeScolaire, Map<Long, String> decisions) {
        colonnes(trimestre);
        if (!Sequences.estTrimestre(trimestre)) {
            throw Erreurs.invalide("Les décisions du conseil de classe se prennent par trimestre (la décision du 3e trimestre vaut pour l'année).");
        }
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

    /** Bulletin existant pour cette période, ou nouveau bulletin (non enregistré) avec les absences relevées. */
    public Bulletin bulletinOuParDefaut(Eleve eleve, String periode, String anneeLibelle) {
        AnneeScolaire annee = anneeService.resoudre(anneeLibelle);
        Bulletin b = bulletinPour(eleve, periode, annee.getLibelle());
        if (b.getId() == null) {
            int[] releve = heuresAbsence(eleve.getId(), periode, annee);
            b.setAbsencesJustifiees(releve[0]);
            b.setAbsencesNonJustifiees(releve[1]);
        }
        b.setDecision(decisionOuAnnuelle(b.getDecision(), eleve.getId(), periode, annee.getLibelle()));
        return b;
    }

    /** Sur le bulletin annuel, sans décision propre, on reprend la décision du 3e trimestre. */
    private String decisionOuAnnuelle(String decision, Long eleveId, String periode, String annee) {
        if ((decision != null && !decision.isBlank()) || !ANNUEL.equals(periode)) return decision;
        return bulletinRepository.findFirstByEleveIdAndTrimestreAndAnneeScolaireOrderByIdDesc(eleveId, "Trimestre 3", annee)
                .map(Bulletin::getDecision).orElse(decision);
    }

    private Bulletin bulletinPour(Eleve eleve, String periode, String annee) {
        return bulletinRepository.findFirstByEleveIdAndTrimestreAndAnneeScolaireOrderByIdDesc(eleve.getId(), periode, annee)
                .orElseGet(() -> new Bulletin(eleve, periode, annee));
    }

    /** Heures d'absence [justifiées, non justifiées] saisies pendant la période. */
    private int[] heuresAbsence(Long eleveId, String periode, AnneeScolaire annee) {
        LocalDate du = annee.debutPeriode(periode);
        LocalDate au = annee.finPeriode(periode);
        int justifiees = 0, nonJustifiees = 0;
        for (Absence a : absenceRepository.findByEleveIdAndDateBetween(eleveId, du, au)) {
            if (Boolean.TRUE.equals(a.getJustifiee())) justifiees += a.getHeures();
            else nonJustifiees += a.getHeures();
        }
        return new int[]{justifiees, nonJustifiees};
    }

    public Etablissement etablissement() {
        return etablissementRepository.findById(1L).orElseGet(Etablissement::new);
    }

    // ------------------------------------------------------------------ calcul de toute la classe

    /** Résultat d'un élève dans une matière : valeur de chaque colonne et moyenne. */
    /** compose = false : l'élève n'a aucune note dans une matière évaluée dans sa classe (compte pour 0, coefficient compté). */
    private record ResultatMatiere(Matiere matiere, List<Double> colonnes, double moyenne, int coefficient, boolean compose) {}

    /** Statistiques de la classe dans une matière. */
    private record StatMatiere(List<Double> moyennes, double min, double max, double moyenne) {}

    private record CalculClasse(
            List<Inscription> inscriptions,
            Map<Long, Map<Long, ResultatMatiere>> parEleve,
            Map<Long, StatMatiere> statsMatieres,
            Map<Long, Double> moyennesGenerales,
            /** Moyennes générales non nulles, de la plus forte à la plus faible */
            List<Double> moyennesClasse,
            /** Par groupe : moyennes de groupe des élèves, triées décroissantes */
            Map<String, List<Double>> moyennesGroupes,
            CoefficientService.Table coefficients,
            /** Matières notées dans la classe pendant la période */
            Map<Long, Matiere> matieres
    ) {}

    /** Préfixe des groupes techniques dans moyennesGroupes. */
    private static final String TECH = "TECH:";

    /** Charge en une fois les notes de la période pour toute la classe et calcule moyennes et rangs. */
    private CalculClasse calculerClasse(Classe classe, List<Colonne> colonnes, String annee, Cache cache) {
        String cle = classe.getId() + "|" + annee + "|" + toutesSequences(colonnes) + "|" + colonnes.size();
        CalculClasse deja = cache.calculs.get(cle);
        if (deja != null) return deja;
        CalculClasse calcul = calculerClasseSansCache(classe, colonnes, annee, cache);
        cache.calculs.put(cle, calcul);
        return calcul;
    }

    private CalculClasse calculerClasseSansCache(Classe classe, List<Colonne> colonnes, String annee, Cache cache) {
        List<Inscription> inscriptions = inscriptionRepository.findByClasseIdAndAnneeScolaire(classe.getId(), annee);
        Set<Long> eleves = inscriptions.stream().map(i -> i.getEleve().getId()).collect(Collectors.toSet());
        Set<String> sequences = new HashSet<>(toutesSequences(colonnes));
        CoefficientService.Table coefficients = coefficientService.table();

        // élève -> matière -> séquence -> notes
        Map<Long, Map<Long, Map<String, List<Double>>>> notes = new HashMap<>();
        Map<Long, Matiere> matieres = new HashMap<>();
        for (Note n : cache.notes.computeIfAbsent(annee, noteRepository::findByAnneeScolaire)) {
            if (n.getMatiere() == null || !eleves.contains(n.getEleve().getId()) || !sequences.contains(n.getSequence())) continue;
            matieres.putIfAbsent(n.getMatiere().getId(), n.getMatiere());
            notes.computeIfAbsent(n.getEleve().getId(), k -> new HashMap<>())
                    .computeIfAbsent(n.getMatiere().getId(), k -> new HashMap<>())
                    .computeIfAbsent(n.getSequence(), k -> new ArrayList<>()).add(n.getValeur());
        }

        Map<Long, Map<Long, ResultatMatiere>> parEleve = new HashMap<>();
        Map<Long, List<Double>> moyennesParMatiere = new HashMap<>();
        Map<Long, Double> moyennesGenerales = new HashMap<>();
        Map<String, List<Double>> moyennesGroupes = new HashMap<>();

        // Matière -> séquences où elle a été évaluée dans la classe (au moins un élève noté)
        Map<Long, Set<String>> evaluees = new HashMap<>();
        notes.values().forEach(parMatiere -> parMatiere.forEach((id, parSequence) ->
                evaluees.computeIfAbsent(id, k -> new HashSet<>()).addAll(parSequence.keySet())));

        for (Long eleveId : eleves) {
            Map<Long, ResultatMatiere> resultats = new HashMap<>();
            Map<String, double[]> groupes = new HashMap<>(); // groupe -> [points, coefs]
            double points = 0;
            int coefs = 0;
            Map<Long, Map<String, List<Double>>> sesNotes = notes.get(eleveId);
            // Élève sans aucune note (arrivé en cours de période…) : non classé, rien n'est compté
            for (Long matiereId : sesNotes == null ? Set.<Long>of() : matieres.keySet()) {
                Matiere m = matieres.get(matiereId);
                Map<String, List<Double>> parSequence = sesNotes.getOrDefault(matiereId, Map.of());
                Set<String> evaluee = evaluees.getOrDefault(matiereId, Set.of());
                // Séquence évaluée dans la classe mais pas composée par l'élève : « / » sur le bulletin, compte pour 0
                List<Double> valeurs = new ArrayList<>();
                List<Double> comptees = new ArrayList<>();
                for (Colonne c : colonnes) {
                    List<String> duneColonne = c.sequences().stream().filter(evaluee::contains).toList();
                    if (duneColonne.isEmpty()) {
                        valeurs.add(null);
                        continue;
                    }
                    double somme = 0;
                    boolean noteeIci = false;
                    for (String s : duneColonne) {
                        List<Double> v = parSequence.getOrDefault(s, List.of());
                        if (!v.isEmpty()) {
                            somme += moyenne(v);
                            noteeIci = true;
                        }
                    }
                    double valeur = somme / duneColonne.size();
                    comptees.add(valeur);
                    valeurs.add(noteeIci ? valeur : null);
                }
                if (comptees.isEmpty()) continue;
                boolean compose = valeurs.stream().anyMatch(Objects::nonNull);
                double moyenneMatiere = moyenne(comptees);
                int coef = coefficients.coefficient(classe.getId(), m);
                resultats.put(m.getId(), new ResultatMatiere(m, valeurs, moyenneMatiere, coef, compose));
                if (compose) moyennesParMatiere.computeIfAbsent(m.getId(), k -> new ArrayList<>()).add(moyenneMatiere);
                points += moyenneMatiere * coef;
                coefs += coef;
                for (String cleGroupe : List.of(groupeDe(m), TECH + groupeTechnique(groupeDe(m)))) {
                    double[] g = groupes.computeIfAbsent(cleGroupe, k -> new double[2]);
                    g[0] += moyenneMatiere * coef;
                    g[1] += coef;
                }
            }
            parEleve.put(eleveId, resultats);
            moyennesGenerales.put(eleveId, coefs > 0 ? points / coefs : 0.0);
            groupes.forEach((g, v) -> moyennesGroupes.computeIfAbsent(g, k -> new ArrayList<>()).add(v[1] > 0 ? v[0] / v[1] : 0));
        }

        Map<Long, StatMatiere> stats = new HashMap<>();
        moyennesParMatiere.forEach((id, liste) -> {
            List<Double> triees = liste.stream().sorted(Comparator.reverseOrder()).toList();
            stats.put(id, new StatMatiere(triees, triees.get(triees.size() - 1), triees.get(0), moyenne(liste)));
        });
        moyennesGroupes.replaceAll((g, l) -> l.stream().sorted(Comparator.reverseOrder()).toList());
        List<Double> moyennesClasse = moyennesGenerales.values().stream()
                .filter(m -> m > 0).sorted(Comparator.reverseOrder()).toList();

        return new CalculClasse(inscriptions, parEleve, stats, moyennesGenerales, moyennesClasse, moyennesGroupes,
                coefficients, matieres);
    }

    // ------------------------------------------------------------------ outils

    private static String groupeDe(Matiere m) {
        return m.getGroupe() != null && GROUPES.containsKey(m.getGroupe()) ? m.getGroupe() : "COMPLEMENTAIRE";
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

    private static Merites merites(double moyenne, Etablissement e) {
        return new Merites(
                moyenne >= e.getSeuilTableauHonneur(),
                moyenne >= e.getSeuilEncouragement(),
                moyenne >= e.getSeuilFelicitations(),
                moyenne < e.getSeuilAvertissement(),
                moyenne < e.getSeuilBlame());
    }

    private static int rang(double moyenne, List<Double> moyennesTriees) {
        int rang = 1;
        for (double m : moyennesTriees) if (m > moyenne + 1e-9) rang++;
        return rang;
    }

    private static double moyenne(List<Double> valeurs) {
        return valeurs == null ? 0.0 : valeurs.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
    }

    /** Cote de l'approche par compétences. */
    public static String cote(double note) {
        if (note >= 18) return "A+";
        if (note >= 16) return "A";
        if (note >= 15) return "B+";
        if (note >= 14) return "B";
        if (note >= 12) return "C+";
        if (note >= 10) return "C";
        return "D";
    }

    /** Niveau d'acquisition des compétences. */
    public static String observation(double note) {
        if (note >= 16) return "CTBA";
        if (note >= 14) return "CBA";
        if (note >= 12) return "CA";
        if (note >= 10) return "CMA";
        return "CNA";
    }

    private static String appreciation(double note) {
        if (note >= 16) return "Excellent";
        if (note >= 14) return "Très bien";
        if (note >= 12) return "Bien";
        if (note >= 10) return "Assez bien";
        if (note >= 8) return "Peut mieux faire";
        return "Insuffisant";
    }

    private static String appreciationMoyenne(double moyenne) {
        if (moyenne >= 18) return "Excellent";
        if (moyenne >= 16) return "Très bien";
        if (moyenne >= 14) return "Bien";
        if (moyenne >= 12) return "Assez bien";
        if (moyenne >= 10) return "Passable";
        if (moyenne >= 8) return "Médiocre";
        return "Insuffisant";
    }

    static double arrondir(double valeur) {
        return Math.round(valeur * 100.0) / 100.0;
    }
}
