package com.gestionnaire.gestion.service;

import com.gestionnaire.gestion.entity.AffectationMatiere;
import com.gestionnaire.gestion.entity.Matiere;
import com.gestionnaire.gestion.repository.AffectationMatiereRepository;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Règle unique pour le coefficient d'une matière dans une classe :
 * celui de l'affectation (page « Affecter matière ») s'il existe, sinon celui de la matière, sinon 1.
 */
@Service
public class CoefficientService {

    private final AffectationMatiereRepository affectationRepository;

    public CoefficientService(AffectationMatiereRepository affectationRepository) {
        this.affectationRepository = affectationRepository;
    }

    /** Charge en une requête toutes les affectations, pour les calculs sur beaucoup de notes. */
    public Table table() {
        return new Table(affectationRepository.findAll());
    }

    public int coefficient(Long classeId, Matiere matiere) {
        if (matiere == null) return 1;
        if (classeId != null) {
            var affectation = affectationRepository.findByClasseIdAndMatiereId(classeId, matiere.getId());
            if (affectation.isPresent() && affectation.get().getCoefficient() != null) {
                return affectation.get().getCoefficient();
            }
        }
        return parDefaut(matiere);
    }

    static int parDefaut(Matiere matiere) {
        return matiere.getCoefficient() != null && matiere.getCoefficient() > 0 ? matiere.getCoefficient() : 1;
    }

    /** Coefficients préchargés : (classe, matière) → affectation. */
    public static class Table {
        private final Map<String, AffectationMatiere> parCle = new HashMap<>();

        Table(List<AffectationMatiere> affectations) {
            for (AffectationMatiere a : affectations) {
                parCle.put(cle(a.getClasse().getId(), a.getMatiere().getId()), a);
            }
        }

        public int coefficient(Long classeId, Matiere matiere) {
            if (matiere == null) return 1;
            AffectationMatiere a = classeId == null ? null : parCle.get(cle(classeId, matiere.getId()));
            if (a != null && a.getCoefficient() != null) return a.getCoefficient();
            return parDefaut(matiere);
        }

        public AffectationMatiere affectation(Long classeId, Long matiereId) {
            return classeId == null || matiereId == null ? null : parCle.get(cle(classeId, matiereId));
        }

        private static String cle(Long classeId, Long matiereId) {
            return classeId + ":" + matiereId;
        }
    }
}
