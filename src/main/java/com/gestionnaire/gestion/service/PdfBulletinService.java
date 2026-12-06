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
import java.util.Base64;
import java.util.List;
import java.util.Locale;

/** Bulletin au format officiel camerounais : en-tête bilingue, matières groupées, cotes, mérites, discipline. */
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

    public byte[] genererPdf(BulletinResponse b, Bulletin complement) {
        Etablissement etab = etablissementRepository.findById(1L).orElseGet(Etablissement::new);
        String html = construireHtml(b, complement, etab);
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

        // ---------- Identité de l'élève
        h.append("<table class=\"infos\">");
        h.append("<tr><td colspan=\"2\"><span class=\"lbl\">Noms et prénoms :</span> <b>").append(esc(b.eleveNomComplet())).append("</b></td>")
                .append("<td><span class=\"lbl\">Classe :</span> <b>").append(esc(b.classeNom())).append("</b></td>")
                .append("<td><span class=\"lbl\">Matricule :</span> ").append(esc(b.matricule())).append("</td></tr>");
        h.append("<tr><td colspan=\"2\"><span class=\"lbl\">Né(e) le :</span> ").append(esc(formaterDate(b.dateNaissance())))
                .append(" <span class=\"lbl\">à</span> ").append(esc(b.lieuNaissance())).append("</td>")
                .append("<td><span class=\"lbl\">Effectif :</span> ").append(esc(b.effectifClasse())).append("</td>")
                .append("<td><span class=\"lbl\">Sexe :</span> ").append(esc(b.sexe()))
                .append(" &#160; <span class=\"lbl\">Redoublant(e) :</span> ").append(Boolean.TRUE.equals(b.redoublant()) ? "Oui" : "Non").append("</td></tr>");
        h.append("<tr><td colspan=\"2\"><span class=\"lbl\">Parent / tuteur :</span> ").append(esc(b.nomParent()))
                .append(" &#160; <span class=\"lbl\">Tél. :</span> ").append(esc(b.telephoneParent())).append("</td>")
                .append("<td colspan=\"2\"><span class=\"lbl\">Professeur principal :</span> ").append(esc(b.professeurPrincipal())).append("</td></tr>");
        h.append("</table>");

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
                if (!g.groupe().equals(m.groupe())) continue;
                h.append("<tr><td class=\"c-matiere\"><b>").append(esc(m.matiere().toUpperCase(Locale.FRENCH))).append("</b>")
                        .append(" &gt;&gt; ").append(esc(m.enseignant()));
                if (m.competence() != null && !m.competence().isBlank()) {
                    h.append("<br/><span class=\"competence\">").append(esc(m.competence())).append("</span>");
                }
                h.append("</td>");
                if (plusieurs) {
                    for (int i = 0; i < colonnes.size(); i++) {
                        Double v = m.notesSequences() != null && i < m.notesSequences().size() ? m.notesSequences().get(i) : null;
                        h.append("<td class=\"ctr\">").append(n(v)).append("</td>");
                    }
                }
                h.append("<td class=\"ctr\"><b>").append(n(m.note())).append("</b></td>")
                        .append("<td class=\"ctr\">").append(esc(m.coefficient())).append("</td>")
                        .append("<td class=\"ctr\">").append(n(m.total())).append("</td>")
                        .append("<td class=\"ctr\">").append(rang(m.rang(), b.sexe())).append("</td>")
                        .append("<td class=\"ctr\"><b>").append(esc(m.cote())).append("</b></td>")
                        .append("<td class=\"ctr\">").append(n(m.moyenneMin())).append("</td>")
                        .append("<td class=\"ctr\">").append(n(m.moyenneMax())).append("</td>")
                        .append("<td class=\"ctr\">").append(esc(m.observation())).append("</td></tr>");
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
        List<Rappel> rappels = b.rappels() != null ? b.rappels() : List.of();
        h.append("<table class=\"bas\"><tr>");
        if (!rappels.isEmpty()) {
            h.append("<td class=\"rappel\"><b>RAPPEL DES MOYENNES</b><br/>");
            for (Rappel r : rappels) {
                h.append(esc(r.libelle())).append(" : <b>").append(n(r.moyenne())).append("</b>");
                if (r.rang() != null) h.append(" (").append(rang(r.rang(), b.sexe())).append(")");
                h.append("<br/>");
            }
            h.append("</td>");
        }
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
            td.rappel { width: 28%; }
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
