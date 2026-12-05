package com.gestionnaire.gestion.security;

import com.gestionnaire.gestion.entity.AffectationMatiere;
import com.gestionnaire.gestion.entity.Classe;
import com.gestionnaire.gestion.entity.Matiere;
import com.gestionnaire.gestion.entity.Role;
import com.gestionnaire.gestion.entity.User;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.AffectationMatiereRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Limite un compte ENSEIGNANT aux classes et matières qui lui sont attribuées
 * (écran « Affecter les matières »). Les autres rôles ne sont pas limités.
 */
@Component
public class AccesEnseignant {

    private final UtilisateurCourant utilisateurCourant;
    private final AffectationMatiereRepository affectationRepository;

    public AccesEnseignant(UtilisateurCourant utilisateurCourant, AffectationMatiereRepository affectationRepository) {
        this.utilisateurCourant = utilisateurCourant;
        this.affectationRepository = affectationRepository;
    }

    /** Attributions de l'enseignant connecté, ou vide si le compte n'est pas un compte enseignant. */
    public Optional<List<AffectationMatiere>> restrictions() {
        User compte = utilisateurCourant.compte();
        if (compte.getRole() != Role.ENSEIGNANT) {
            return Optional.empty();
        }
        if (compte.getEnseignant() == null) {
            throw Erreurs.interdit("Votre compte n'est relié à aucune fiche enseignant. Demandez à l'administrateur de le relier.");
        }
        return Optional.of(affectationRepository.findByEnseignantId(compte.getEnseignant().getId()));
    }

    /** Classes accessibles (null = toutes). */
    public Set<Long> classesAutorisees() {
        return restrictions()
                .map(liste -> liste.stream().map(a -> a.getClasse().getId()).collect(Collectors.toSet()))
                .orElse(null);
    }

    /** Couples « classe:matière » accessibles (null = tous). */
    public Set<String> matieresAutorisees() {
        return restrictions()
                .map(liste -> liste.stream().map(a -> cle(a.getClasse().getId(), a.getMatiere().getId())).collect(Collectors.toSet()))
                .orElse(null);
    }

    public static String cle(Long classeId, Long matiereId) {
        return classeId + ":" + matiereId;
    }

    /** Saisie de notes : l'enseignant doit enseigner cette matière dans cette classe. */
    public void verifierNote(Classe classe, Matiere matiere) {
        Set<String> autorisees = matieresAutorisees();
        if (autorisees != null && (classe == null || !autorisees.contains(cle(classe.getId(), matiere.getId())))) {
            throw Erreurs.interdit("Vous n'enseignez pas " + matiere.getNom()
                    + (classe != null ? " en " + classe.getNom() : " dans la classe de cet élève") + " : saisie refusée.");
        }
    }

    /** Appel / absences : l'enseignant doit intervenir dans la classe. */
    public void verifierClasse(Long classeId) {
        Set<Long> autorisees = classesAutorisees();
        if (autorisees != null && (classeId == null || !autorisees.contains(classeId))) {
            throw Erreurs.interdit("Vous n'intervenez pas dans cette classe.");
        }
    }
}
