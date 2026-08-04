package com.gestionnaire.gestion.service;

import com.gestionnaire.gestion.dto.BulletinResponse;
import com.gestionnaire.gestion.entity.*;
import com.gestionnaire.gestion.repository.*;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class BulletinService {

    private final NoteRepository noteRepository;
    private final InscriptionRepository inscriptionRepository;
    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;

    public BulletinService(
            NoteRepository noteRepository,
            InscriptionRepository inscriptionRepository,
            EleveRepository eleveRepository,
            EnseignantRepository enseignantRepository
    ) {
        this.noteRepository = noteRepository;
        this.inscriptionRepository = inscriptionRepository;
        this.eleveRepository = eleveRepository;
        this.enseignantRepository = enseignantRepository;
    }

    public BulletinResponse genererBulletin(Long eleveId, String trimestre, String anneeScolaire) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new RuntimeException("Élève introuvable"));

        Inscription inscription = inscriptionRepository.findByEleveIdAndAnneeScolaire(eleveId, anneeScolaire)
                .orElseThrow(() -> new RuntimeException("Aucune inscription trouvée pour cette année scolaire"));

        Classe classe = inscription.getClasse();

        List<Inscription> inscriptionsClasse = inscriptionRepository
                .findByClasseIdAndAnneeScolaire(classe.getId(), anneeScolaire);

        // Notes de l'élève concerné
        List<Note> notesEleve = noteRepository.findByEleveIdAndTrimestreAndAnneeScolaire(eleveId, trimestre, anneeScolaire);

        // Pour chaque matière, calculer la moyenne de CLASSE sur cette matière (tous les élèves)
        Map<String, List<Double>> notesParMatiereClasse = new HashMap<>();
        for (Inscription insc : inscriptionsClasse) {
            List<Note> notes = noteRepository.findByEleveIdAndTrimestreAndAnneeScolaire(
                    insc.getEleve().getId(), trimestre, anneeScolaire
            );
            for (Note n : notes) {
                notesParMatiereClasse
                        .computeIfAbsent(n.getMatiere().getNom(), k -> new ArrayList<>())
                        .add(n.getValeur());
            }
        }

        // Construire les lignes du bulletin (une par matière de l'élève)
        List<BulletinResponse.LigneMatiere> lignes = new ArrayList<>();
        double totalPoints = 0;
        int totalCoefficients = 0;

        for (Note note : notesEleve) {
            Matiere matiere = note.getMatiere();
            double total = note.getValeur() * matiere.getCoefficient();
            totalPoints += total;
            totalCoefficients += matiere.getCoefficient();

            double moyenneClasseMatiere = notesParMatiereClasse.getOrDefault(matiere.getNom(), List.of())
                    .stream().mapToDouble(Double::doubleValue).average().orElse(0.0);

            String enseignantNom = enseignantRepository.findAll().stream()
                    .filter(e -> e.getMatiere().equalsIgnoreCase(matiere.getNom()))
                    .findFirst()
                    .map(e -> e.getPrenom() + " " + e.getNom())
                    .orElse("—");

            lignes.add(new BulletinResponse.LigneMatiere(
                    matiere.getNom(),
                    note.getValeur(),
                    matiere.getCoefficient(),
                    arrondir(total),
                    arrondir(moyenneClasseMatiere),
                    appreciation(note.getValeur()),
                    enseignantNom
            ));
        }

        double moyenneGenerale = totalCoefficients > 0 ? totalPoints / totalCoefficients : 0.0;

        // Moyennes générales de TOUS les élèves de la classe, pour rang + extrêmes + moyenne de classe
        List<Double> moyennesClasse = inscriptionsClasse.stream()
                .map(insc -> calculerMoyenneGenerale(insc.getEleve().getId(), trimestre, anneeScolaire))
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
                inscriptionsClasse.size(),
                inscription.getRedoublant(),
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

    private double calculerMoyenneGenerale(Long eleveId, String trimestre, String anneeScolaire) {
        List<Note> notes = noteRepository.findByEleveIdAndTrimestreAndAnneeScolaire(eleveId, trimestre, anneeScolaire);
        double totalPoints = 0;
        int totalCoef = 0;
        for (Note n : notes) {
            totalPoints += n.getValeur() * n.getMatiere().getCoefficient();
            totalCoef += n.getMatiere().getCoefficient();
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