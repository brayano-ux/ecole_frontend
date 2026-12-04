package com.gestionnaire.gestion.service;

import com.gestionnaire.gestion.dto.BulletinResponse;
import com.gestionnaire.gestion.entity.*;
import com.gestionnaire.gestion.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Service
public class BulletinService {

    private final NoteRepository noteRepository;
    private final InscriptionRepository inscriptionRepository;
    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;
    private final MatiereRepository matiereRepository;
    private final AffectationMatiereRepository affectationRepository;

    public BulletinService(
            NoteRepository noteRepository,
            InscriptionRepository inscriptionRepository,
            EleveRepository eleveRepository,
            EnseignantRepository enseignantRepository,
            MatiereRepository matiereRepository,
            AffectationMatiereRepository affectationRepository
    ) {
        this.noteRepository = noteRepository;
        this.inscriptionRepository = inscriptionRepository;
        this.eleveRepository = eleveRepository;
        this.enseignantRepository = enseignantRepository;
        this.matiereRepository = matiereRepository;
        this.affectationRepository = affectationRepository;
    }

    private static final Map<String, List<String>> SEQUENCES_PAR_TRIMESTRE = Map.of(
            "Trimestre 1", List.of("Séquence 1", "Séquence 2"),
            "Trimestre 2", List.of("Séquence 3", "Séquence 4"),
            "Trimestre 3", List.of("Séquence 5")
    );

    public BulletinResponse genererBulletin(Long eleveId, String trimestre, String anneeScolaire) {
        if (eleveId == null || eleveId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "L'ID de l'élève est invalide.");
        }

        List<String> sequences = SEQUENCES_PAR_TRIMESTRE.get(trimestre);
        if (sequences == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Trimestre invalide : " + trimestre);
        }

        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Élève introuvable avec l'ID : " + eleveId));

        Inscription inscription = inscriptionRepository.findByEleveIdAndAnneeScolaire(eleveId, anneeScolaire)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Aucune inscription trouvée pour cet élève en " + anneeScolaire));

        Classe classe = inscription.getClasse();

        List<Inscription> inscriptionsClasse = inscriptionRepository
                .findByClasseIdAndAnneeScolaire(classe.getId(), anneeScolaire);

        // Notes de l'élève concerné, pour toutes les séquences du trimestre
        List<Note> notesEleve = noteRepository.findByEleveIdAndSequenceInAndAnneeScolaire(eleveId, sequences, anneeScolaire);

        // Moyenne de classe par matière
        Map<String, List<Double>> notesParMatiereClasse = new HashMap<>();
        for (Inscription insc : inscriptionsClasse) {
            List<Note> notes = noteRepository.findByEleveIdAndSequenceInAndAnneeScolaire(
                    insc.getEleve().getId(), sequences, anneeScolaire
            );
            for (Note n : notes) {
                if (n.getMatiere() != null && n.getMatiere().getNom() != null) {
                    notesParMatiereClasse
                            .computeIfAbsent(n.getMatiere().getNom(), k -> new ArrayList<>())
                            .add(n.getValeur());
                }
            }
        }

        // Construction des lignes — moyenne par matière sur les séquences du trimestre
        Map<Matiere, List<Double>> notesParMatiereEleve = new LinkedHashMap<>();
        for (Note note : notesEleve) {
            if (note.getMatiere() == null) continue;
            notesParMatiereEleve
                    .computeIfAbsent(note.getMatiere(), k -> new ArrayList<>())
                    .add(note.getValeur());
        }

        List<BulletinResponse.LigneMatiere> lignes = new ArrayList<>();
        double totalPoints = 0;
        int totalCoefficients = 0;

        for (Map.Entry<Matiere, List<Double>> entry : notesParMatiereEleve.entrySet()) {
            Matiere matiere = entry.getKey();
            double moyenneMatiereEleve = entry.getValue().stream()
                    .mapToDouble(Double::doubleValue).average().orElse(0.0);

            int coefficient = coefficientPour(classe.getId(), matiere.getId());
            double total = moyenneMatiereEleve * coefficient;
            totalPoints += total;
            totalCoefficients += coefficient;
            double moyenneClasseMatiere = notesParMatiereClasse.getOrDefault(matiere.getNom(), List.of())
                    .stream().mapToDouble(Double::doubleValue).average().orElse(0.0);

            String enseignantNom = enseignantRepository.findAll().stream()
                    .filter(e -> e.getMatiere() != null && e.getMatiere().equalsIgnoreCase(matiere.getNom()))
                    .findFirst()
                    .map(e -> e.getPrenom() + " " + e.getNom())
                    .orElse("—");

            lignes.add(new BulletinResponse.LigneMatiere(
                    matiere.getNom(),
                    arrondir(moyenneMatiereEleve),
                    coefficient,
                    arrondir(total),
                    arrondir(moyenneClasseMatiere),
                    appreciation(moyenneMatiereEleve),
                    enseignantNom
            ));
        }

        double moyenneGenerale = totalCoefficients > 0 ? totalPoints / totalCoefficients : 0.0;

        // Calcul des rangs et extrêmes
        List<Double> moyennesClasse = inscriptionsClasse.stream()
                .map(insc -> calculerMoyenneGenerale(insc.getEleve().getId(), classe.getId(), sequences, anneeScolaire))
                .filter(m -> m > 0)
                .sorted(Comparator.reverseOrder())
                .toList();

        int rang = 1;
        for (double m : moyennesClasse) {
            if (m > moyenneGenerale) rang++;
        }

        double moyennePlusForte = moyennesClasse.isEmpty() ? 0 : moyennesClasse.get(0);
        double moyennePlusFaible = moyennesClasse.isEmpty() ? 0 : moyennesClasse.get(moyennesClasse.size() - 1);
        double moyenneClasseGlobale = moyennesClasse.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);

        String professeurPrincipalNom = (classe.getProfesseurPrincipal() != null)
                ? classe.getProfesseurPrincipal().getPrenom() + " " + classe.getProfesseurPrincipal().getNom()
                : "—";

        Boolean redoublant = inscription.getRedoublant() != null ? inscription.getRedoublant() : false;

        return new BulletinResponse(
                eleve.getId(),
                eleve.getPrenom() + " " + eleve.getNom(),
                eleve.getMatricule(),
                eleve.getSexe(),
                eleve.getDateNaissance() != null ? eleve.getDateNaissance().toString() : "",
                eleve.getLieuNaissance(),
                classe.getNom(),
                inscriptionsClasse.size(),
                redoublant,
                professeurPrincipalNom,
                trimestre,
                anneeScolaire,
                lignes,
                arrondir(totalPoints),
                totalCoefficients,
                arrondir(moyenneGenerale),
                rang,
                arrondir(moyennePlusForte),
                arrondir(moyennePlusFaible),
                arrondir(moyenneClasseGlobale)
        );
    }

    /**
     * Coefficient d'une matière pour une classe : celui de l'affectation (page "Affecter matière")
     * s'il existe, sinon le coefficient par défaut de la matière, sinon 1.
     */
    private int coefficientPour(Long classeId, Long matiereId) {
        if (matiereId == null) return 1;
        if (classeId != null) {
            Optional<Integer> coefAffectation = affectationRepository
                    .findByClasseIdAndMatiereId(classeId, matiereId)
                    .map(AffectationMatiere::getCoefficient);
            if (coefAffectation.isPresent() && coefAffectation.get() != null) {
                return coefAffectation.get();
            }
        }
        return matiereRepository.findById(matiereId)
                .map(Matiere::getCoefficient)
                .filter(Objects::nonNull)
                .orElse(1);
    }

    private double calculerMoyenneGenerale(Long eleveId, Long classeId, List<String> sequences, String anneeScolaire) {
        List<Note> notes = noteRepository.findByEleveIdAndSequenceInAndAnneeScolaire(eleveId, sequences, anneeScolaire);

        Map<Long, List<Double>> parMatiere = new HashMap<>();
        for (Note n : notes) {
            if (n.getMatiere() != null) {
                parMatiere.computeIfAbsent(n.getMatiere().getId(), k -> new ArrayList<>()).add(n.getValeur());
            }
        }

        double totalPoints = 0;
        int totalCoef = 0;
        for (Map.Entry<Long, List<Double>> entry : parMatiere.entrySet()) {
            double moyenneMatiere = entry.getValue().stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
            int coef = coefficientPour(classeId, entry.getKey());
            totalPoints += moyenneMatiere * coef;
            totalCoef += coef;
        }
        return totalCoef > 0 ? totalPoints / totalCoef : 0.0;
    }

    private String appreciation(double note) {
        if (note >= 16) return "Excellent";
        if (note >= 14) return "Très bien";
        if (note >= 12) return "Bien";
        if (note >= 10) return "Assez bien";
        if (note >= 8) return "Peut mieux faire";
        return "Insuffisant";
    }

    private double arrondir(double valeur) {
        return Math.round(valeur * 100.0) / 100.0;
    }
}