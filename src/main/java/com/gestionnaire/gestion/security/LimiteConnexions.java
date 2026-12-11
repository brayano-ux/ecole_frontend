package com.gestionnaire.gestion.security;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Freine les essais de mots de passe depuis le réseau de l'école :
 *  - 5 échecs sur un même compte depuis un même poste : 5 minutes de blocage pour ce compte sur ce poste ;
 *  - 20 échecs depuis un même poste, tous comptes confondus : 15 minutes de blocage pour ce poste.
 * Une connexion réussie efface les échecs du compte sur ce poste.
 */
@Component
public class LimiteConnexions {

    static final int MAX_PAR_COMPTE = 5;
    static final int MAX_PAR_POSTE = 20;
    private static final Duration FENETRE = Duration.ofMinutes(15);
    private static final Duration BLOCAGE_COMPTE = Duration.ofMinutes(5);
    private static final Duration BLOCAGE_POSTE = Duration.ofMinutes(15);

    private static final class Compteur {
        int echecs;
        Instant premier = Instant.now();
        Instant bloqueJusqua;
    }

    private final Map<String, Compteur> compteurs = new ConcurrentHashMap<>();

    /** Refuse la tentative si ce compte ou ce poste est bloqué. */
    public void verifier(String adresse, String email) {
        Instant maintenant = Instant.now();
        for (String cle : new String[]{cleCompte(adresse, email), clePoste(adresse)}) {
            Compteur c = compteurs.get(cle);
            if (c != null && c.bloqueJusqua != null && maintenant.isBefore(c.bloqueJusqua)) {
                long minutes = Math.max(1, Duration.between(maintenant, c.bloqueJusqua).toSeconds() / 60 + 1);
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "Trop de tentatives de connexion. Réessayez dans " + minutes + " minute" + (minutes > 1 ? "s" : "") + ".");
            }
        }
    }

    public void echec(String adresse, String email) {
        compter(cleCompte(adresse, email), MAX_PAR_COMPTE, BLOCAGE_COMPTE);
        compter(clePoste(adresse), MAX_PAR_POSTE, BLOCAGE_POSTE);
        nettoyer();
    }

    public void reussite(String adresse, String email) {
        compteurs.remove(cleCompte(adresse, email));
    }

    /** Lève le blocage d'un compte sur tous les postes (mot de passe réinitialisé). */
    public void oublierCompte(String email) {
        String fin = "|" + (email == null ? "" : email.trim().toLowerCase(Locale.ROOT));
        compteurs.keySet().removeIf(cle -> cle.endsWith(fin));
    }

    private void compter(String cle, int max, Duration blocage) {
        compteurs.compute(cle, (k, c) -> {
            Instant maintenant = Instant.now();
            if (c == null || (c.bloqueJusqua == null && c.premier.plus(FENETRE).isBefore(maintenant))
                    || (c.bloqueJusqua != null && maintenant.isAfter(c.bloqueJusqua))) {
                c = new Compteur();
            }
            c.echecs++;
            if (c.echecs >= max) c.bloqueJusqua = maintenant.plus(blocage);
            return c;
        });
    }

    /** Oublie les compteurs périmés (la carte ne grossit pas indéfiniment). */
    private void nettoyer() {
        if (compteurs.size() < 1000) return;
        Instant limite = Instant.now().minus(FENETRE);
        for (Iterator<Compteur> it = compteurs.values().iterator(); it.hasNext(); ) {
            Compteur c = it.next();
            if ((c.bloqueJusqua == null || c.bloqueJusqua.isBefore(Instant.now())) && c.premier.isBefore(limite)) it.remove();
        }
    }

    private static String cleCompte(String adresse, String email) {
        return adresse + "|" + (email == null ? "" : email.trim().toLowerCase(Locale.ROOT));
    }

    private static String clePoste(String adresse) {
        return adresse + "|*";
    }
}
