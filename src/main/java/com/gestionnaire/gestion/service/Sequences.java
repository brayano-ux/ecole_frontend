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
}
