package com.gestionnaire.gestion.service;

import java.util.List;
import java.util.Map;

/** Découpage de l'année en 6 séquences et 3 trimestres (système camerounais). */
public final class Sequences {

    private Sequences() {}

    public static final List<String> TOUTES = List.of(
            "Séquence 1", "Séquence 2", "Séquence 3", "Séquence 4", "Séquence 5", "Séquence 6"
    );

    public static final List<String> TRIMESTRES = List.of("Trimestre 1", "Trimestre 2", "Trimestre 3");

    public static final Map<String, List<String>> PAR_TRIMESTRE = Map.of(
            "Trimestre 1", List.of("Séquence 1", "Séquence 2"),
            "Trimestre 2", List.of("Séquence 3", "Séquence 4"),
            "Trimestre 3", List.of("Séquence 5", "Séquence 6")
    );

    public static boolean estValide(String sequence) {
        return sequence != null && TOUTES.contains(sequence);
    }

    public static boolean estTrimestre(String periode) {
        return periode != null && PAR_TRIMESTRE.containsKey(periode);
    }

    /** Séquences couvertes par une période de bulletin : un trimestre (2 séquences) ou une séquence seule. Null si invalide. */
    public static List<String> sequencesDe(String periode) {
        if ("Annuel".equals(periode)) return TOUTES;
        if (estTrimestre(periode)) return PAR_TRIMESTRE.get(periode);
        if (estValide(periode)) return List.of(periode);
        return null;
    }

    /** Trimestre auquel appartient une séquence ("Séquence 3" -> "Trimestre 2"). */
    public static String trimestreDe(String sequence) {
        return PAR_TRIMESTRE.entrySet().stream()
                .filter(e -> e.getValue().contains(sequence))
                .map(Map.Entry::getKey).findFirst().orElse(null);
    }
}
