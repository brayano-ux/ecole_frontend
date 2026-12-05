package com.gestionnaire.gestion.service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Orthographe unique des niveaux, pour que « 6 eme », « 6e », « 6ième » et « 6ème »
 * désignent le même niveau (frais de scolarité, statistiques, passage de classe).
 */
public final class Niveaux {

    /** Niveaux de l'enseignement secondaire, dans l'ordre. */
    public static final List<String> STANDARD = List.of("6ème", "5ème", "4ème", "3ème", "2nde", "1ère", "Tle");

    private static final Pattern NUMERO = Pattern.compile("^(\\d+)(e|eme|em|ieme|me)?$");

    private Niveaux() {}

    public static String normaliser(String saisi) {
        if (saisi == null) {
            return null;
        }
        String brut = saisi.trim().replaceAll("\\s+", " ");
        String compact = Normalizer.normalize(brut, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replace(".", "").replace(" ", "");

        Matcher m = NUMERO.matcher(compact);
        if (m.matches()) {
            int n = Integer.parseInt(m.group(1));
            return switch (n) {
                case 1 -> "1ère";
                case 2 -> "2nde";
                default -> n + "ème";
            };
        }
        return switch (compact) {
            case "2nd", "2nde", "seconde" -> "2nde";
            case "1er", "1ere", "1re", "premiere" -> "1ère";
            case "tle", "term", "terminale" -> "Tle";
            case "sixieme" -> "6ème";
            case "cinquieme" -> "5ème";
            case "quatrieme" -> "4ème";
            case "troisieme" -> "3ème";
            default -> brut;
        };
    }
}
