package com.gestionnaire.gestion.service;

import com.gestionnaire.gestion.dto.BulletinResponse;
import com.gestionnaire.gestion.dto.BulletinResponse.LigneMatiere;
import com.gestionnaire.gestion.dto.BulletinResponse.Rappel;
import com.gestionnaire.gestion.dto.BulletinResponse.SousTotal;
import com.gestionnaire.gestion.entity.Bulletin;
import com.gestionnaire.gestion.entity.Etablissement;
import com.gestionnaire.gestion.repository.EtablissementRepository;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Bulletins au format camerounais, en deux modèles :
 *  - GENERAL : enseignement général (matières littéraires, scientifiques, complémentaires) ;
 *  - TECHNIQUE : enseignement technique (enseignement général, professionnel, divers ; colonnes Éval., 1er - dernier, visa).
 * En-tête bilingue, photo de l'élève à droite de son identité.
 */
@Service
public class PdfBulletinService {

    private final EtablissementRepository etablissementRepository;

    private String logoParDefaut = "";
    private String cachetParDefaut = "";

    /** Version installable : chaque école dépose son propre logo, aucun logo par défaut. */
    private final boolean modeBureau;

    public PdfBulletinService(EtablissementRepository etablissementRepository, org.springframework.core.env.Environment env) {
        this.etablissementRepository = etablissementRepository;
        this.modeBureau = java.util.Arrays.asList(env.getActiveProfiles()).contains("bureau");
    }

    @PostConstruct
    public void initImages() {
        this.logoParDefaut = modeBureau ? "" : chargerImageBase64("images/image1.jpeg", "image/jpeg");
        // Pas de cachet par défaut : image2.png est un bandeau, pas un tampon. Le cachet se dépose dans « Établissement ».
    }

    public static final String MODELE_GENERAL = "GENERAL";
    public static final String MODELE_TECHNIQUE = "TECHNIQUE";

    /** Modèle demandé, GENERAL par défaut ; refuse une valeur inconnue. */
    public static String modele(String demande) {
        if (demande == null || demande.isBlank()) return MODELE_GENERAL;
        String m = demande.trim().toUpperCase(Locale.ROOT);
        if (!m.equals(MODELE_GENERAL) && !m.equals(MODELE_TECHNIQUE)) {
            throw com.gestionnaire.gestion.exception.Erreurs.invalide("Modèle de bulletin inconnu : " + demande + " (GENERAL ou TECHNIQUE).");
        }
        return m;
    }

    public byte[] genererPdf(BulletinResponse b, Bulletin complement) {
        return genererPdf(b, complement, MODELE_GENERAL);
    }

    public byte[] genererPdf(BulletinResponse b, Bulletin complement, String modele) {
        Etablissement etab = etablissementRepository.findById(1L).orElseGet(Etablissement::new);
        String html = MODELE_TECHNIQUE.equals(modele(modele))
                ? construireHtmlTechnique(b, complement, etab)
                : construireHtml(b, complement, etab);
        try (ByteArrayOutputStream os = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            builder.withHtmlContent(html, null);
            builder.toStream(os);
            builder.run();
            return os.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la génération du PDF : " + e.getMessage(), e);
        }
    }

    private String chargerImageBase64(String cheminRessource, String mime) {
        try (InputStream is = new ClassPathResource(cheminRessource).getInputStream()) {
            return "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(is.readAllBytes());
        } catch (Exception e) {
            return "";
        }
    }

    // ------------------------------------------------------------------ formatage

    private static String esc(String valeur) {
        if (valeur == null) return "";
        return valeur.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }

    private static String esc(Object valeur) {
        return valeur == null ? "" : esc(valeur.toString());
    }

    private static String n(Double v) {
        return v == null ? "—" : String.format(Locale.FRANCE, "%.2f", v);
    }

    private static String vide(String v, String defaut) {
        return v == null || v.isBlank() ? defaut : v;
    }

    private static int entier(Integer v) {
        return v == null ? 0 : v;
    }

    /** « 1er », « 1re », « 15e ». */
    private static String rang(Integer rang, String sexe) {
        if (rang == null) return "—";
        if (rang == 1) return "F".equalsIgnoreCase(sexe) ? "1re" : "1er";
        return rang + "e";
    }

    private static String formaterDate(String dateIso) {
        if (dateIso == null || dateIso.isBlank()) return "";
        String[] parts = dateIso.split("-");
        if (parts.length != 3) return dateIso;
        return parts[2] + "/" + parts[1] + "/" + parts[0];
    }

    private static String caseACocher(boolean cochee) {
        return "<span class=\"case\">" + (cochee ? "X" : "&#160;") + "</span>";
    }

    // ------------------------------------------------------------------ parties communes

    /** En-tête bilingue, coordonnées et titre. */
    private void entete(StringBuilder h, BulletinResponse b, Etablissement e, String logo) {
        // ---------- En-tête bilingue
        h.append("<table class=\"entete\"><tr>");
        h.append("<td class=\"entete-cote\">")
                .append("<b>RÉPUBLIQUE DU CAMEROUN</b><br/><i>Paix - Travail - Patrie</i><br/>")
                .append("MINISTÈRE DES ENSEIGNEMENTS SECONDAIRES<br/>")
                .append(esc(vide(e.getDelegationRegionaleFr(), ""))).append("<br/>")
                .append(esc(vide(e.getDelegationDepartementaleFr(), ""))).append("<br/>")
                .append("<b>").append(esc(e.getNomFr())).append("</b>")
                .append("</td>");
        h.append("<td class=\"entete-logo\">");
        if (!logo.isEmpty()) h.append("<img src=\"").append(logo).append("\" class=\"logo\"/>");
        h.append("</td>");
        h.append("<td class=\"entete-cote\">")
                .append("<b>REPUBLIC OF CAMEROON</b><br/><i>Peace - Work - Fatherland</i><br/>")
                .append("MINISTRY OF SECONDARY EDUCATION<br/>")
                .append(esc(vide(e.getDelegationRegionaleEn(), ""))).append("<br/>")
                .append(esc(vide(e.getDelegationDepartementaleEn(), ""))).append("<br/>")
                .append("<b>").append(esc(vide(e.getNomEn(), e.getNomFr()))).append("</b>")
                .append("</td>");
        h.append("</tr></table>");

        StringBuilder contact = new StringBuilder();
        if (e.getBoitePostale() != null && !e.getBoitePostale().isBlank()) contact.append("BP ").append(e.getBoitePostale()).append(" ");
        if (e.getVille() != null && !e.getVille().isBlank()) contact.append(e.getVille()).append(" ");
        if (e.getTelephone() != null && !e.getTelephone().isBlank()) contact.append("— Tél. : ").append(e.getTelephone());
        if (!contact.isEmpty()) h.append("<p class=\"contact\">").append(esc(contact.toString().trim())).append("</p>");

        h.append("<div class=\"titre\">").append(esc(b.titre())).append("<span class=\"annee\"> — Année scolaire ")
                .append(esc(b.anneeScolaire())).append("</span></div>");

    }

    /** Identité de l'élève, avec sa photo à droite (cadre vide quand l'élève n'en a pas). */
    private static void identite(StringBuilder h, BulletinResponse b, boolean technique) {
        boolean photo = b.photo() != null && b.photo().startsWith("data:image/");
        h.append("<table class=\"infos\">");
        h.append("<tr><td colspan=\"2\"><span class=\"lbl\">Noms et prénoms :</span> <b>").append(esc(b.eleveNomComplet())).append("</b></td>")
                .append("<td><span class=\"lbl\">Classe :</span> <b>").append(esc(b.classeNom())).append("</b></td>")
                .append("<td><span class=\"lbl\">").append(technique ? "ID unique" : "Matricule").append(" :</span> ")
                .append(esc(b.matricule())).append("</td>");
        if (photo) {
            h.append("<td rowspan=\"3\" class=\"photo\"><img src=\"").append(b.photo()).append("\" class=\"photo\"/></td>");
        } else {
            h.append("<td rowspan=\"3\" class=\"photo\"><div class=\"sans-photo\">Photo</div></td>");
        }
        h.append("</tr>");
        h.append("<tr><td colspan=\"2\"><span class=\"lbl\">Né(e) le :</span> ").append(esc(formaterDate(b.dateNaissance())))
                .append(" <span class=\"lbl\">à</span> ").append(esc(b.lieuNaissance())).append("</td>")
                .append("<td><span class=\"lbl\">Effectif :</span> ").append(esc(b.effectifClasse())).append("</td>")
                .append("<td><span class=\"lbl\">Sexe :</span> ").append(esc(b.sexe()))
                .append(" &#160; <span class=\"lbl\">Redoublant(e) :</span> ").append(Boolean.TRUE.equals(b.redoublant()) ? "Oui" : "Non").append("</td></tr>");
        h.append("<tr><td colspan=\"2\"><span class=\"lbl\">").append(technique ? "Parents / tuteur (contacts)" : "Parent / tuteur").append(" :</span> ")
                .append(esc(b.nomParent()))
                .append(" &#160; <span class=\"lbl\">Tél. :</span> ").append(esc(b.telephoneParent())).append("</td>")
                .append("<td colspan=\"2\"><span class=\"lbl\">Professeur principal :</span> ").append(esc(b.professeurPrincipal())).append("</td></tr>");
        h.append("</table>");
    }

    // ------------------------------------------------------------------ page

    private String construireHtml(BulletinResponse b, Bulletin c, Etablissement e) {
        List<String> colonnes = b.colonnes() != null ? b.colonnes() : List.of();
        boolean plusieurs = colonnes.size() > 1;
        int colsNotes = plusieurs ? colonnes.size() + 1 : 1;
        int totalColonnes = 1 + colsNotes + 7;
        String logo = vide(e.getLogo(), logoParDefaut);
        String cachet = vide(e.getCachet(), cachetParDefaut);

        StringBuilder h = new StringBuilder();
        h.append("<!DOCTYPE html><html><head><meta charset=\"UTF-8\"/><style>").append(css()).append("</style></head><body>");
        entete(h, b, e, logo);
        identite(h, b, false);

        // ---------- Tableau des notes
        h.append("<table class=\"notes\"><thead><tr>");
        h.append("<th class=\"c-matiere\">MATIÈRES / Compétences évaluées</th>");
        if (plusieurs) {
            for (String col : colonnes) h.append("<th>").append(esc(col)).append("</th>");
            h.append("<th>Moy. /20</th>");
        } else {
            h.append("<th>Note /20</th>");
        }
        h.append("<th>Coef</th><th>N × C</th><th>Rang</th><th>Cote</th><th>Min</th><th>Max</th><th class=\"c-obs\">Obs.</th>");
        h.append("</tr></thead><tbody>");

        List<LigneMatiere> matieres = b.matieres() != null ? b.matieres() : List.of();
        List<SousTotal> groupes = b.groupes() != null ? b.groupes() : List.of();
        for (SousTotal g : groupes) {
            h.append("<tr class=\"groupe\"><td colspan=\"").append(totalColonnes).append("\">").append(esc(g.libelle())).append("</td></tr>");
            for (LigneMatiere m : matieres) {
                if (!g.groupe().equals(m.groupe()) || m.total() == null) continue; // « Non évalué » : rien à montrer
                boolean notee = m.note() != null;
                h.append("<tr><td class=\"c-matiere\"><b>").append(esc(m.matiere().toUpperCase(Locale.FRENCH))).append("</b>")
                        .append(" &gt;&gt; ").append(esc(m.enseignant()));
                if (m.competence() != null && !m.competence().isBlank()) {
                    h.append("<br/><span class=\"competence\">").append(esc(m.competence())).append("</span>");
                }
                h.append("</td>");
                if (plusieurs) {
                    for (int i = 0; i < colonnes.size(); i++) {
                        Double v = m.notesSequences() != null && i < m.notesSequences().size() ? m.notesSequences().get(i) : null;
                        h.append("<td class=\"ctr\">").append(v == null ? "/" : n(v)).append("</td>");
                    }
                }
                h.append("<td class=\"ctr\"><b>").append(notee ? n(m.note()) : "/").append("</b></td>")
                        .append("<td class=\"ctr\">").append(esc(m.coefficient())).append("</td>")
                        .append("<td class=\"ctr\">").append(n(m.total())).append("</td>")
                        .append("<td class=\"ctr\">").append(notee ? rang(m.rang(), b.sexe()) : "/").append("</td>")
                        .append("<td class=\"ctr\"><b>").append(notee ? esc(m.cote()) : "/").append("</b></td>")
                        .append("<td class=\"ctr\">").append(n(m.moyenneMin())).append("</td>")
                        .append("<td class=\"ctr\">").append(n(m.moyenneMax())).append("</td>")
                        .append("<td class=\"ctr\">").append(esc(notee ? m.observation() : m.appreciation())).append("</td></tr>");
            }
            h.append("<tr class=\"sous-total\"><td colspan=\"").append(1 + colsNotes).append("\">Sous-total ")
                    .append(esc(g.libelle().toLowerCase(Locale.FRENCH))).append(" — Moyenne : <b>").append(n(g.moyenne())).append("</b></td>")
                    .append("<td class=\"ctr\">").append(esc(g.totalCoefficients())).append("</td>")
                    .append("<td class=\"ctr\">").append(n(g.totalPoints())).append("</td>")
                    .append("<td class=\"ctr\">").append(rang(g.rang(), b.sexe())).append("</td>")
                    .append("<td class=\"ctr\">").append(g.moyenne() != null ? BulletinService.cote(g.moyenne()) : "").append("</td>")
                    .append("<td colspan=\"3\"></td></tr>");
        }
        h.append("<tr class=\"total\"><td colspan=\"").append(1 + colsNotes).append("\">TOTAL GÉNÉRAL</td>")
                .append("<td class=\"ctr\">").append(esc(b.totalCoefficients())).append("</td>")
                .append("<td class=\"ctr\">").append(n(b.totalPoints())).append("</td>")
                .append("<td colspan=\"5\" class=\"ctr\">Moyenne : ").append(n(b.moyenneGenerale())).append(" / 20</td></tr>");
        h.append("</tbody></table>");

        // ---------- Blocs Moyenne / Mérites / Discipline / Classe
        BulletinResponse.Merites me = b.merites() != null ? b.merites() : new BulletinResponse.Merites(false, false, false, false, false);
        int absJ = c != null ? entier(c.getAbsencesJustifiees()) : 0;
        int absNJ = c != null ? entier(c.getAbsencesNonJustifiees()) : 0;
        h.append("<table class=\"blocs\"><tr><th>MOYENNE</th><th>MÉRITES</th><th>DISCIPLINE</th><th>CLASSE</th></tr><tr>");
        h.append("<td>")
                .append(ligne("Total général", n(b.totalPoints())))
                .append(ligne("Total coef.", esc(b.totalCoefficients())))
                .append(ligne("Moyenne", "<b>" + n(b.moyenneGenerale()) + " / 20</b>"))
                .append(ligne("Rang", "<b>" + rang(b.rang(), b.sexe()) + " sur " + esc(b.effectifClasse()) + "</b>"))
                .append(ligne("Cote", esc(b.cote()) + " (" + esc(b.observation()) + ")"))
                .append(ligne("Appréciation", esc(b.appreciationMoyenne())))
                .append("</td>");
        h.append("<td>")
                .append(ligne("Tableau d'honneur", caseACocher(me.tableauHonneur())))
                .append(ligne("Encouragements", caseACocher(me.encouragements())))
                .append(ligne("Félicitations", caseACocher(me.felicitations())))
                .append(ligne("Avertissement travail", caseACocher(me.avertissementTravail())))
                .append(ligne("Blâme travail", caseACocher(me.blameTravail())))
                .append("</td>");
        h.append("<td>")
                .append(ligne("Absences justifiées", absJ + " h"))
                .append(ligne("Absences non justifiées", absNJ + " h"))
                .append(ligne("Retards", String.valueOf(c != null ? entier(c.getRetards()) : 0)))
                .append(ligne("Consignes", (c != null ? entier(c.getConsignesHeures()) : 0) + " h"))
                .append(ligne("Exclusion", (c != null ? entier(c.getExclusionJours()) : 0) + " j"))
                .append(ligne("Avertissement conduite", caseACocher(c != null && Boolean.TRUE.equals(c.getAvertissementConduite()))))
                .append(ligne("Blâme conduite", caseACocher(c != null && Boolean.TRUE.equals(c.getBlameConduite()))))
                .append("</td>");
        h.append("<td>")
                .append(ligne("Moyenne de la classe", n(b.moyenneClasse())))
                .append(ligne("Moyenne du premier", n(b.moyennePlusForte())))
                .append(ligne("Moyenne du dernier", n(b.moyennePlusFaible())))
                .append(ligne("Taux de réussite", b.tauxReussite() == null ? "—" : String.format(Locale.FRANCE, "%.1f %%", b.tauxReussite())))
                .append("</td>");
        h.append("</tr></table>");

        // ---------- Rappel des moyennes et légende
        List<Rappel> rappels = b.rappels() != null && !b.rappels().isEmpty() ? b.rappels()
                : b.rappelsTrimestres() != null ? b.rappelsTrimestres() : List.of();
        h.append(rappelDesMoyennes(b, b.totalCoefficients() != null && b.totalCoefficients() > 0, rappels));
        h.append("<table class=\"bas\"><tr>");
        h.append("<td class=\"legende\"><b>LÉGENDE</b><br/>")
                .append("CTBA : Compétence Très Bien Acquise (16 à 20) — CBA : Compétence Bien Acquise (14 à 16)<br/>")
                .append("CA : Compétence Acquise (12 à 14) — CMA : Compétence Moyennement Acquise (10 à 12)<br/>")
                .append("CNA : Compétence Non Acquise (moins de 10)<br/>")
                .append("Cotes : A+ (18-20) · A (16-18) · B+ (15-16) · B (14-15) · C+ (12-14) · C (10-12) · D (&lt; 10)")
                .append("</td></tr></table>");

        // ---------- Conseil de classe
        String discipline = c != null ? vide(c.getDiscipline(), "") : "";
        String appreciation = c != null ? vide(c.getAppreciationGenerale(), "") : "";
        String decision = c != null ? vide(c.getDecision(), "") : "";
        h.append("<div class=\"conseil\">");
        if (!discipline.isEmpty()) h.append("<p><span class=\"lbl\">Conduite :</span> ").append(esc(discipline)).append("</p>");
        h.append("<p><span class=\"lbl\">Appréciation du conseil de classe :</span> ").append(esc(appreciation)).append("</p>");
        h.append("<p><span class=\"lbl\">DÉCISION DU CONSEIL DE CLASSE :</span> <b>")
                .append(decision.isEmpty() ? "........................................................" : esc(decision)).append("</b></p>");
        h.append("</div>");

        // ---------- Signatures
        h.append("<table class=\"signatures\"><tr>")
                .append("<td>Visa du parent</td>")
                .append("<td>Observation et visa du professeur principal</td>")
                .append("<td>Observation et visa de l'administration<br/>")
                .append(esc(vide(e.getVille(), ""))).append(e.getVille() != null && !e.getVille().isBlank() ? ", le ......................" : "")
                .append("</td></tr><tr class=\"espace\"><td></td><td></td><td>");
        if (!cachet.isEmpty()) h.append("<img src=\"").append(cachet).append("\" class=\"cachet\"/><br/>");
        h.append("<b>").append(esc(vide(e.getChefTitre(), "Le Chef d'établissement"))).append("</b>");
        if (e.getChefNom() != null && !e.getChefNom().isBlank()) h.append("<br/>").append(esc(e.getChefNom()));
        h.append("</td></tr></table>");

        h.append("</body></html>");
        return h.toString();
    }

    // ------------------------------------------------------------------ modèle technique

    private String construireHtmlTechnique(BulletinResponse b, Bulletin c, Etablissement e) {
        List<String> colonnes = b.colonnes() != null ? b.colonnes() : List.of();
        boolean plusieurs = colonnes.size() > 1;
        boolean trimestre = b.trimestre() != null && b.trimestre().startsWith("Trimestre");
        int colsEval = plusieurs ? colonnes.size() : 0;
        String logo = vide(e.getLogo(), logoParDefaut);
        String cachet = vide(e.getCachet(), cachetParDefaut);
        String sexe = b.sexe();

        StringBuilder h = new StringBuilder();
        h.append("<!DOCTYPE html><html><head><meta charset=\"UTF-8\"/><style>").append(css()).append(cssTechnique())
                .append("</style></head><body>");
        entete(h, b, e, logo);
        identite(h, b, true);

        // ---------- Tableau des notes
        h.append("<table class=\"notes tech\"><thead><tr>");
        h.append("<th class=\"t-matiere\">Matière &gt;&gt; Enseignant</th><th class=\"t-comp\">Compétences visées</th>");
        if (plusieurs) {
            for (int i = 0; i < colonnes.size(); i++) {
                String libelle = colonnes.get(i);
                if (trimestre && b.sequences() != null && i < b.sequences().size()) {
                    libelle = "Éval. " + b.sequences().get(i).replace("Séquence", "").trim();
                }
                h.append("<th>").append(esc(libelle)).append(" /20</th>");
            }
        }
        h.append("<th>Note /20</th><th>Cf.</th><th>Note x Cf.</th><th>C</th><th>Rg</th><th>Moy. gén.</th>")
                .append("<th>1er - D. note</th><th class=\"t-app\">Appréciation</th><th class=\"t-visa\">Visa</th>");
        h.append("</tr></thead><tbody>");

        List<LigneMatiere> lignes = b.matieres() != null ? b.matieres() : List.of();
        Map<String, SousTotal> sousTotaux = new LinkedHashMap<>();
        if (b.groupesTechniques() != null) b.groupesTechniques().forEach(g -> sousTotaux.put(g.groupe(), g));
        int avantNote = 2 + colsEval;

        for (var groupe : BulletinService.GROUPES_TECHNIQUES.entrySet()) {
            List<LigneMatiere> duGroupe = new ArrayList<>(lignes.stream()
                    .filter(l -> groupe.getKey().equals(BulletinService.groupeTechnique(l.groupe()))).toList());
            if (duGroupe.isEmpty()) continue;
            duGroupe.sort(Comparator.comparing(LigneMatiere::matiere, String.CASE_INSENSITIVE_ORDER));
            for (LigneMatiere l : duGroupe) {
                boolean notee = l.note() != null;
                h.append("<tr><td class=\"t-matiere\"><b>").append(esc(l.matiere().toUpperCase(Locale.FRENCH))).append("</b>")
                        .append(" &gt;&gt; ").append(esc(l.enseignant())).append("</td>")
                        .append("<td class=\"t-comp\">").append(esc(vide(l.competence(), ""))).append("</td>");
                for (int i = 0; i < colsEval; i++) {
                    Double v = l.notesSequences() != null && i < l.notesSequences().size() ? l.notesSequences().get(i) : null;
                    h.append("<td class=\"ctr\">").append(v == null ? "/" : n(v)).append("</td>");
                }
                h.append("<td class=\"ctr\"><b>").append(notee ? n(l.note()) : "/").append("</b></td>")
                        .append("<td class=\"ctr\">").append(esc(l.coefficient())).append("</td>")
                        .append("<td class=\"ctr\">").append(l.total() != null ? n(l.total()) : "/").append("</td>")
                        .append("<td class=\"ctr\">").append(notee ? esc(l.cote()) : "/").append("</td>")
                        .append("<td class=\"ctr\">").append(notee ? rang(l.rang(), sexe) : "/").append("</td>")
                        .append("<td class=\"ctr\">").append(n(l.moyenneClasseMatiere())).append("</td>")
                        .append("<td class=\"ctr\">").append(ecart(l.moyenneMax(), l.moyenneMin())).append("</td>")
                        .append("<td class=\"ctr\">").append(esc(notee ? l.observation() : l.appreciation())).append("</td>")
                        .append("<td></td></tr>");
            }
            SousTotal g = sousTotaux.get(groupe.getKey());
            h.append("<tr class=\"sous-total\"><td colspan=\"").append(avantNote).append("\">").append(esc(groupe.getValue()));
            if (g != null) h.append(" — moyenne : ").append(n(g.moyenne())).append(" / 20");
            h.append("</td>");
            if (g == null) {
                h.append("<td colspan=\"9\"></td></tr>");
                continue;
            }
            h.append("<td class=\"ctr\">").append(n(g.moyenne())).append("</td>")
                    .append("<td class=\"ctr\">").append(esc(g.totalCoefficients())).append("</td>")
                    .append("<td class=\"ctr\">").append(n(g.totalPoints())).append("</td>")
                    .append("<td class=\"ctr\">").append(g.moyenne() != null ? BulletinService.cote(g.moyenne()) : "").append("</td>")
                    .append("<td class=\"ctr\">").append(rang(g.rang(), sexe)).append("</td>")
                    .append("<td class=\"ctr\">").append(n(g.moyenneClasse())).append("</td>")
                    .append("<td class=\"ctr\">").append(ecart(g.moyenneMax(), g.moyenneMin())).append("</td>")
                    .append("<td class=\"ctr\">").append(g.moyenne() != null ? BulletinService.observation(g.moyenne()) : "").append("</td>")
                    .append("<td></td></tr>");
        }
        // Aucune note sur la période : pas de moyenne, cote ni appréciation
        boolean note = b.totalCoefficients() != null && b.totalCoefficients() > 0;
        h.append("<tr class=\"total\"><td colspan=\"").append(avantNote).append("\">TOTAL GÉNÉRAL</td>")
                .append("<td class=\"ctr\">").append(note ? n(b.moyenneGenerale()) : "/").append("</td>")
                .append("<td class=\"ctr\">").append(esc(b.totalCoefficients())).append("</td>")
                .append("<td class=\"ctr\">").append(note ? n(b.totalPoints()) : "/").append("</td>")
                .append("<td class=\"ctr\">").append(note ? esc(b.cote()) : "/").append("</td>")
                .append("<td class=\"ctr\">").append(note ? rang(b.rang(), sexe) : "/").append("</td>")
                .append("<td class=\"ctr\">").append(n(b.moyenneClasse())).append("</td>")
                .append("<td class=\"ctr\">").append(ecart(b.moyennePlusForte(), b.moyennePlusFaible())).append("</td>")
                .append("<td class=\"ctr\">").append(note ? esc(b.observation()) : "/").append("</td><td></td></tr>");
        h.append("</tbody></table>");

        // ---------- Travail / Discipline / Classe
        BulletinResponse.Merites me = b.merites() != null ? b.merites() : new BulletinResponse.Merites(false, false, false, false, false);
        Map<String, Integer> parNiveau = new LinkedHashMap<>();
        for (String niveau : List.of("CTBA", "CBA", "CA", "CMA", "CNA")) parNiveau.put(niveau, 0);
        for (LigneMatiere l : lignes) {
            if (l.note() != null && parNiveau.containsKey(l.observation())) parNiveau.merge(l.observation(), 1, Integer::sum);
        }
        h.append("<table class=\"blocs tech\"><tr><th colspan=\"3\">TRAVAIL</th><th colspan=\"2\">DISCIPLINE</th><th>CLASSE</th></tr>");
        h.append("<tr class=\"sous-th\"><td>MOYENNE</td><td>MÉRITES</td><td>APPRÉCIATIONS</td><td colspan=\"2\"></td><td></td></tr><tr>");
        h.append("<td>")
                .append(ligne("Total gén.", n(b.totalPoints())))
                .append(ligne("Total gén. coefs", esc(b.totalCoefficients())))
                .append(ligne(trimestre ? "Moy. trim." : "Moyenne", "<b>" + (note ? n(b.moyenneGenerale()) : "/") + "</b>"))
                .append(ligne(trimestre ? "Rang trim." : "Rang", "<b>" + rang(b.rang(), sexe) + " sur " + esc(b.effectifClasse()) + "</b>"))
                .append(ligne("Appréciation", note ? esc(b.appreciationMoyenne()) : "Non classé(e)"))
                .append("</td>");
        h.append("<td>")
                .append(ligne("Tab. d'honneur", ouiNon(me.tableauHonneur())))
                .append(ligne("Encouragements", ouiNon(me.encouragements())))
                .append(ligne("Félicitations", ouiNon(me.felicitations())))
                .append(ligne("Avert. travail", ouiNon(me.avertissementTravail())))
                .append(ligne("Blâme travail", ouiNon(me.blameTravail())))
                .append("</td><td>");
        parNiveau.forEach((niveau, nombre) -> h.append(ligne(niveau, String.valueOf(nombre))));
        h.append("</td>");
        h.append("<td>")
                .append(ligne("Abs. justifiées", (c != null ? entier(c.getAbsencesJustifiees()) : 0) + " h"))
                .append(ligne("Abs. non justifiées", (c != null ? entier(c.getAbsencesNonJustifiees()) : 0) + " h"))
                .append(ligne("Nb retards", String.valueOf(c != null ? entier(c.getRetards()) : 0)))
                .append(ligne("Consignes", (c != null ? entier(c.getConsignesHeures()) : 0) + " h"))
                .append("</td><td>")
                .append(ligne("Avert. conduite", ouiNon(c != null && Boolean.TRUE.equals(c.getAvertissementConduite()))))
                .append(ligne("Blâme conduite", ouiNon(c != null && Boolean.TRUE.equals(c.getBlameConduite()))))
                .append(ligne("Exclusion temp.", (c != null ? entier(c.getExclusionJours()) : 0) + " j"))
                .append(ligne("Exclusion déf.", ouiNon(c != null && Boolean.TRUE.equals(c.getExclusionDefinitive()))))
                .append("</td>");
        h.append("<td>")
                .append(ligne("Moy. générale", n(b.moyenneClasse())))
                .append(ligne("Moy. dernier", n(b.moyennePlusFaible())))
                .append(ligne("Moy. 1er", n(b.moyennePlusForte())))
                .append(ligne("Nbr admis", esc(b.nombreAdmis())))
                .append(ligne("Effectif", esc(b.effectifClasse())))
                .append(ligne("Taux de réussite", b.tauxReussite() == null ? "—" : String.format(Locale.FRANCE, "%.2f %%", b.tauxReussite())))
                .append("</td></tr></table>");

        // ---------- Rappel des moyennes et matières à travailler
        h.append(rappelDesMoyennes(b, note, b.rappelsTrimestres() != null ? b.rappelsTrimestres() : List.of()));
        h.append("<table class=\"bas\">");
        List<String> efforts = lignes.stream().filter(l -> l.note() != null && l.note() < 10)
                .map(l -> esc(l.matiere().toUpperCase(Locale.FRENCH)) + " (" + n(l.note()) + ")").toList();
        h.append("<tr><td><b>Matières nécessitant des efforts :</b> ")
                .append(efforts.isEmpty() ? "aucune" : String.join(" - ", efforts)).append("</td></tr></table>");

        // ---------- Conseil de classe
        String appreciation = c != null ? vide(c.getAppreciationGenerale(), "") : "";
        String decision = c != null ? vide(c.getDecision(), "") : "";
        String discipline = c != null ? vide(c.getDiscipline(), "") : "";
        h.append("<div class=\"conseil\">");
        if (!discipline.isEmpty()) h.append("<p><span class=\"lbl\">Conduite :</span> ").append(esc(discipline)).append("</p>");
        h.append("<p><span class=\"lbl\">Appréciation du conseil de classe :</span> ").append(esc(appreciation)).append("</p>");
        h.append("<p><span class=\"lbl\">DÉCISION DU CONSEIL DE CLASSE :</span> <b>")
                .append(decision.isEmpty() ? "........................................................" : esc(decision)).append("</b></p>");
        h.append("</div>");

        h.append("<p class=\"abrev\"><b>Définition des abréviations :</b> Cf. : coefficient — C : cote — Rg : rang — ")
                .append("Moy. gén. : moyenne de la classe dans la matière — 1er - D. note : meilleure et plus faible moyenne de la classe — ")
                .append("CTBA : compétence très bien acquise (16-20) — CBA : bien acquise (14-16) — CA : acquise (12-14) — ")
                .append("CMA : moyennement acquise (10-12) — CNA : non acquise (&lt; 10).</p>");

        // ---------- Signatures
        String ville = vide(e.getVille(), "");
        h.append("<p class=\"fait\">Fait à ").append(ville.isEmpty() ? "......................" : esc(ville))
                .append(", le ......................</p>");
        h.append("<table class=\"signatures\"><tr>")
                .append("<td>Visa du parent ou tuteur</td>")
                .append("<td>Visa du professeur principal</td>")
                .append("<td>Visa de l'administration</td>")
                .append("</tr><tr class=\"espace\"><td></td><td></td><td>");
        if (!cachet.isEmpty()) h.append("<img src=\"").append(cachet).append("\" class=\"cachet\"/><br/>");
        h.append("<b>").append(esc(vide(e.getChefTitre(), "Le Chef d'établissement"))).append("</b>");
        if (e.getChefNom() != null && !e.getChefNom().isBlank()) h.append("<br/>").append(esc(e.getChefNom()));
        h.append("</td></tr></table>");

        h.append("</body></html>");
        return h.toString();
    }

    /** « 16,00 - 4,00 » : plus forte et plus faible moyenne de la classe. */
    private static String ecart(Double max, Double min) {
        if (max == null || min == null) return "—";
        return n(max) + " - " + n(min);
    }

    private static String ouiNon(boolean v) {
        return v ? "<b>OUI</b>" : "NON";
    }

    private static String cssTechnique() {
        return """
            table.tech th { font-size: 6.5px; }
            table.tech td { font-size: 7px; }
            .t-matiere { width: 22%; text-align: left; }
            .t-comp { width: 18%; text-align: left; font-size: 6.3px; font-style: italic; }
            .t-app { width: 7%; }
            .t-visa { width: 4%; }
            table.blocs.tech td { width: auto; }
            tr.sous-th td { background-color: #eef1f4; font-weight: bold; text-align: center; font-size: 7px; }
            .abrev { font-size: 6.3px; margin: 3px 0 0; }
            .fait { text-align: right; margin: 4px 10px 0 0; font-size: 7.5px; }
            """;
    }

    /**
     * Bandeau « RAPPEL DES MOYENNES » : période, moyenne et rang de l'élève en grand,
     * puis les moyennes des autres périodes (séquences du trimestre ou trimestres de l'année).
     */
    private static String rappelDesMoyennes(BulletinResponse b, boolean note, List<Rappel> autres) {
        String periode = b.trimestre() == null ? "" : b.trimestre().replaceAll(" (\\d)$", " n°$1");
        StringBuilder h = new StringBuilder("<table class=\"rappel-moy\">");
        h.append("<tr><th colspan=\"3\">RAPPEL DES MOYENNES</th></tr>");
        h.append("<tr class=\"fort\"><td class=\"periode\">").append(esc(periode)).append("</td>")
                .append("<td>Moyenne de l'élève : <span class=\"gros\">").append(note ? n(b.moyenneGenerale()) : "/")
                .append("</span></td>")
                .append("<td>Rang de l'élève : <span class=\"gros\">").append(note ? rang(b.rang(), b.sexe()) : "/")
                .append("</span> sur ").append(esc(b.effectifClasse())).append("</td></tr>");
        if (!autres.isEmpty()) {
            List<String> morceaux = new ArrayList<>();
            for (Rappel r : autres) {
                String libelle = r.libelle().replace("Trimestre ", "M. trim. ").replace("Séquence ", "M. séq. ");
                morceaux.add(esc(libelle) + " : <b>" + (r.moyenne() == null ? "/" : n(r.moyenne())) + "</b>"
                        + (r.rang() != null ? " (" + rang(r.rang(), b.sexe()) + ")" : ""));
            }
            h.append("<tr class=\"autres\"><td colspan=\"3\">")
                    .append(String.join(" &#160;&#160;|&#160;&#160; ", morceaux)).append("</td></tr>");
        }
        return h.append("</table>").toString();
    }

    private static String ligne(String libelle, String valeur) {
        return "<div class=\"ligne\"><span class=\"lbl\">" + esc(libelle) + " :</span> " + valeur + "</div>";
    }

    private static String css() {
        return """
            @page { size: A4; margin: 8mm 9mm; }
            body { font-family: Helvetica, Arial, sans-serif; font-size: 7.5px; color: #111; }
            table { width: 100%; border-collapse: collapse; }
            .lbl { font-weight: bold; }
            .ctr { text-align: center; }

            table.entete td { vertical-align: top; }
            .entete-cote { width: 40%; text-align: center; font-size: 7px; line-height: 1.35; }
            .entete-logo { width: 20%; text-align: center; }
            .logo { max-height: 62px; max-width: 90px; }
            .contact { text-align: center; font-size: 7px; margin: 2px 0 0; }

            .titre { text-align: center; font-weight: bold; font-size: 11px; margin: 4px 0; padding: 3px;
                     border: 1.2px solid #000; background-color: #dfe6ee; }
            .annee { font-size: 8.5px; font-weight: normal; }

            table.infos { margin-bottom: 4px; }
            table.infos td { border: 1px solid #777; padding: 2px 3px; }
            table.infos td.photo { width: 52px; padding: 1px; text-align: center; vertical-align: middle; }
            img.photo { width: 48px; height: 60px; }
            div.sans-photo { width: 46px; height: 58px; border: 1px dashed #94a3b8; color: #94a3b8; font-size: 6px; line-height: 58px; text-align: center; }

            table.notes th, table.notes td { border: 1px solid #333; padding: 1.5px 2px; }
            table.notes th { background-color: #d9d9d9; font-size: 7px; text-align: center; }
            .c-matiere { width: 34%; text-align: left; }
            .c-obs { width: 7%; }
            .competence { font-size: 6.5px; font-style: italic; color: #333; }
            tr.groupe td { background-color: #bcc9d6; font-weight: bold; text-align: center; font-size: 7.5px; }
            tr.sous-total td { background-color: #eef1f4; font-weight: bold; }
            tr.total td { background-color: #d9d9d9; font-weight: bold; }

            table.blocs { margin-top: 4px; }
            table.blocs th { background-color: #d9d9d9; border: 1px solid #333; font-size: 7.5px; padding: 2px; }
            table.blocs td { border: 1px solid #333; vertical-align: top; padding: 2px 3px; width: 25%; }
            .ligne { margin: 1px 0; }
            .case { display: inline-block; width: 7px; height: 7px; border: 0.8px solid #000; text-align: center;
                    font-size: 6.5px; line-height: 7px; font-weight: bold; }

            table.bas { margin-top: 4px; }
            table.bas td { border: 1px solid #333; vertical-align: top; padding: 2px 3px; }
            table.rappel-moy { margin-top: 5px; border: 1.2px solid #000; }
            table.rappel-moy th { background-color: #bcc9d6; border: 1px solid #333; font-size: 8px; padding: 2px; letter-spacing: 0.5px; }
            table.rappel-moy td { border: 1px solid #333; text-align: center; vertical-align: middle; }
            tr.fort td { font-size: 9px; font-weight: bold; padding: 4px 3px; width: 38%; }
            tr.fort td.periode { width: 24%; background-color: #eef1f4; }
            .gros { font-size: 15px; font-weight: bold; color: #000; }
            tr.autres td { font-size: 7.5px; padding: 2px 3px; background-color: #f6f8fa; }
            td.legende { font-size: 6.8px; }

            .conseil { margin-top: 4px; border: 1px solid #333; padding: 2px 4px; }
            .conseil p { margin: 2px 0; }

            table.signatures { margin-top: 5px; }
            table.signatures td { width: 33%; text-align: center; font-weight: bold; vertical-align: top; font-size: 7.5px; }
            tr.espace td { height: 62px; font-weight: normal; }
            .cachet { max-width: 70px; max-height: 60px; }
            """;
    }
}
