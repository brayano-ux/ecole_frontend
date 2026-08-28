package com.gestionnaire.gestion.service;

import com.gestionnaire.gestion.dto.BulletinResponse;
import com.gestionnaire.gestion.entity.Bulletin;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;

@Service
public class PdfBulletinService {

    public byte[] genererPdf(BulletinResponse b, Bulletin complement) {
        String html = construireHtml(b, complement);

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

    /**
     * Échappe les caractères spéciaux XML pour éviter de casser le parsing
     * (openhtmltopdf exige du XHTML strictement valide, contrairement à un
     * navigateur qui tolère du HTML mal formé).
     */
    private String esc(String valeur) {
        if (valeur == null) return "";
        return valeur
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private String esc(Object valeur) {
        return valeur == null ? "" : esc(valeur.toString());
    }

    private String construireHtml(BulletinResponse b, Bulletin c) {
        StringBuilder lignesMatieres = new StringBuilder();
        for (BulletinResponse.LigneMatiere m : b.matieres()) {
            lignesMatieres.append("<tr>")
                    .append("<td class=\"col-matiere\">").append(esc(m.matiere())).append("</td>")
                    .append("<td class=\"col-centre\">").append(esc(m.note())).append("</td>")
                    .append("<td class=\"col-centre\">").append(esc(m.coefficient())).append("</td>")
                    .append("<td class=\"col-centre\">").append(esc(m.total())).append("</td>")
                    .append("<td class=\"col-centre\">").append(esc(m.moyenneClasseMatiere())).append("</td>")
                    .append("<td class=\"col-appreciation\">").append(esc(m.appreciation())).append("</td>")
                    .append("<td class=\"col-enseignant\">").append(esc(m.enseignant())).append("</td>")
                    .append("</tr>");
        }

        String redoublantTexte = Boolean.TRUE.equals(b.redoublant()) ? "Oui" : "Non";
        String dateNaissanceAffichee = formaterDate(b.dateNaissance());

        int absJust = c != null && c.getAbsencesJustifiees() != null ? c.getAbsencesJustifiees() : 0;
        int absNonJust = c != null && c.getAbsencesNonJustifiees() != null ? c.getAbsencesNonJustifiees() : 0;
        int retards = c != null && c.getRetards() != null ? c.getRetards() : 0;
        String discipline = c != null && c.getDiscipline() != null && !c.getDiscipline().isBlank()
                ? c.getDiscipline() : "Aucune remarque.";
        String appreciationGenerale = c != null && c.getAppreciationGenerale() != null
                ? c.getAppreciationGenerale() : "";
        String decision = c != null && c.getDecision() != null ? c.getDecision() : "";

        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>");
        html.append("<html>");
        html.append("<head>");
        html.append("<meta charset=\"UTF-8\"/>");
        html.append("<style>").append(css()).append("</style>");
        html.append("</head>");
        html.append("<body>");

        html.append("<div class=\"entete\">");
        html.append("  <div class=\"entete-col\">");
        html.append("    <p class=\"entete-titre\">REPUBLIQUE DU CAMEROUN</p>");
        html.append("    <p class=\"entete-devise\">Paix - Travail - Patrie</p>");
        html.append("    <p class=\"entete-ministere\">MINISTERE DES ENSEIGNEMENTS SECONDAIRES</p>");
        html.append("  </div>");
        html.append("  <div class=\"entete-col entete-droite\">");
        html.append("    <p class=\"entete-titre\">REPUBLIC OF CAMEROON</p>");
        html.append("    <p class=\"entete-devise\">Peace - Work - Fatherland</p>");
        html.append("    <p class=\"entete-ministere\">MINISTRY OF SECONDARY EDUCATION</p>");
        html.append("  </div>");
        html.append("</div>");

        html.append("<p class=\"nom-etablissement\">ECOLE NUMERIQUE</p>");

        html.append("<p class=\"titre-bulletin\">BULLETIN DE NOTES — ").append(esc(b.trimestre())).append("</p>");
        html.append("<p class=\"sous-titre\">Année scolaire ").append(esc(b.anneeScolaire())).append("</p>");

        html.append("<table class=\"tableau-infos\">");
        html.append("  <tr>");
        html.append("    <td><span class=\"label\">Nom et Prénom :</span> ").append(esc(b.eleveNomComplet())).append("</td>");
        html.append("    <td><span class=\"label\">Matricule :</span> ").append(esc(b.matricule())).append("</td>");
        html.append("  </tr>");
        html.append("  <tr>");
        html.append("    <td><span class=\"label\">Sexe :</span> ").append(esc(b.sexe())).append("</td>");
        html.append("    <td><span class=\"label\">Né(e) le :</span> ").append(esc(dateNaissanceAffichee))
                .append(" à ").append(esc(b.lieuNaissance())).append("</td>");
        html.append("  </tr>");
        html.append("  <tr>");
        html.append("    <td><span class=\"label\">Classe :</span> ").append(esc(b.classeNom())).append("</td>");
        html.append("    <td><span class=\"label\">Effectif classe :</span> ").append(esc(b.effectifClasse())).append("</td>");
        html.append("  </tr>");
        html.append("  <tr>");
        html.append("    <td><span class=\"label\">Redoublant(e) :</span> ").append(esc(redoublantTexte)).append("</td>");
        html.append("    <td><span class=\"label\">Professeur Principal :</span> ").append(esc(b.professeurPrincipal())).append("</td>");
        html.append("  </tr>");
        html.append("</table>");

        html.append("<table class=\"tableau-notes\">");
        html.append("  <thead>");
        html.append("    <tr>");
        html.append("      <th class=\"col-matiere\">Discipline</th>");
        html.append("      <th class=\"col-centre\">Note /20</th>");
        html.append("      <th class=\"col-centre\">Coef.</th>");
        html.append("      <th class=\"col-centre\">Total</th>");
        html.append("      <th class=\"col-centre\">Moy. classe</th>");
        html.append("      <th class=\"col-appreciation\">Appréciation</th>");
        html.append("      <th class=\"col-enseignant\">Enseignant(e)</th>");
        html.append("    </tr>");
        html.append("  </thead>");
        html.append("  <tbody>");
        html.append(lignesMatieres);
        html.append("    <tr class=\"ligne-total\">");
        html.append("      <td colspan=\"2\"><strong>TOTAUX</strong></td>");
        html.append("      <td class=\"col-centre\"><strong>").append(esc(b.totalCoefficients())).append("</strong></td>");
        html.append("      <td class=\"col-centre\"><strong>").append(esc(b.totalPoints())).append("</strong></td>");
        html.append("      <td colspan=\"3\"></td>");
        html.append("    </tr>");
        html.append("  </tbody>");
        html.append("</table>");

        html.append("<table class=\"tableau-resume\">");
        html.append("  <thead>");
        html.append("    <tr>");
        html.append("      <th>Moyenne Générale</th>");
        html.append("      <th>Rang</th>");
        html.append("      <th>Moy. la plus forte</th>");
        html.append("      <th>Moy. la plus faible</th>");
        html.append("      <th>Moyenne de classe</th>");
        html.append("    </tr>");
        html.append("  </thead>");
        html.append("  <tbody>");
        html.append("    <tr>");
        html.append("      <td>").append(esc(b.moyenneGenerale())).append("/20</td>");
        html.append("      <td>").append(esc(b.rang())).append(" / ").append(esc(b.effectifClasse())).append("</td>");
        html.append("      <td>").append(esc(b.moyennePlusForte())).append("</td>");
        html.append("      <td>").append(esc(b.moyennePlusFaible())).append("</td>");
        html.append("      <td>").append(esc(b.moyenneClasse())).append("</td>");
        html.append("    </tr>");
        html.append("  </tbody>");
        html.append("</table>");

        html.append("<table class=\"tableau-discipline\">");
        html.append("  <thead>");
        html.append("    <tr>");
        html.append("      <th>Absences justifiées</th>");
        html.append("      <th>Absences non justifiées</th>");
        html.append("      <th>Retards</th>");
        html.append("      <th>Discipline</th>");
        html.append("    </tr>");
        html.append("  </thead>");
        html.append("  <tbody>");
        html.append("    <tr>");
        html.append("      <td class=\"col-centre\">").append(absJust).append(" h</td>");
        html.append("      <td class=\"col-centre\">").append(absNonJust).append(" h</td>");
        html.append("      <td class=\"col-centre\">").append(retards).append("</td>");
        html.append("      <td>").append(esc(discipline)).append("</td>");
        html.append("    </tr>");
        html.append("  </tbody>");
        html.append("</table>");

        html.append("<div class=\"bloc-appreciation\">");
        html.append("  <p class=\"label\">Appréciation générale du Conseil de Classe</p>");
        html.append("  <p class=\"texte-appreciation\">").append(esc(appreciationGenerale)).append("</p>");
        html.append("</div>");

        html.append("<div class=\"bloc-decision\">");
        html.append("  <p><span class=\"label\">Décision du Conseil de Classe :</span> ")
                .append("<strong>").append(esc(decision)).append("</strong></p>");
        html.append("</div>");

        html.append("<table class=\"tableau-signatures\">");
        html.append("  <tr>");
        html.append("    <td>Le Professeur Principal</td>");
        html.append("    <td>Les Parents</td>");
        html.append("    <td>Le Chef d'Établissement</td>");
        html.append("  </tr>");
        html.append("  <tr class=\"ligne-signature-espace\">");
        html.append("    <td></td><td></td><td></td>");
        html.append("  </tr>");
        html.append("</table>");

        html.append("</body>");
        html.append("</html>");

        return html.toString();
    }

    private String formaterDate(String dateIso) {
        if (dateIso == null || dateIso.isBlank()) return "";
        String[] parts = dateIso.split("-");
        if (parts.length != 3) return dateIso;
        return parts[2] + "/" + parts[1] + "/" + parts[0];
    }

    private String css() {
        return """
            @page { size: A4; margin: 15mm; }
            body { font-family: Helvetica, Arial, sans-serif; font-size: 10px; color: #1a1a1a; }

            .entete { display: table; width: 100%; margin-bottom: 8px; }
            .entete-col { display: table-cell; width: 50%; text-align: center; }
            .entete-titre { font-weight: bold; font-size: 10px; margin: 1px 0; }
            .entete-devise { font-style: italic; font-size: 9px; margin: 1px 0; }
            .entete-ministere { font-size: 9px; margin: 1px 0; }

            .nom-etablissement { text-align: center; font-weight: bold; font-size: 14px; margin: 10px 0 4px; }

            .titre-bulletin { text-align: center; font-weight: bold; font-size: 13px; text-transform: uppercase; margin: 10px 0 2px; }
            .sous-titre { text-align: center; font-size: 10px; margin: 0 0 10px; }

            table.tableau-infos { width: 100%; border-collapse: collapse; margin-bottom: 10px; }
            table.tableau-infos td { padding: 3px 4px; font-size: 10px; border: 1px solid #999; }
            .label { font-weight: bold; }

            table.tableau-notes { width: 100%; border-collapse: collapse; margin-bottom: 10px; }
            table.tableau-notes th, table.tableau-notes td {
                border: 1px solid #333; padding: 4px; font-size: 9px;
            }
            table.tableau-notes th { background-color: #e0e0e0; font-weight: bold; text-align: center; }
            .col-matiere { width: 20%; }
            .col-centre { text-align: center; width: 8%; }
            .col-appreciation { width: 15%; }
            .col-enseignant { width: 20%; }
            .ligne-total { background-color: #f2f2f2; }

            table.tableau-resume { width: 100%; border-collapse: collapse; margin-bottom: 10px; }
            table.tableau-resume th, table.tableau-resume td {
                border: 1px solid #333; padding: 5px; text-align: center; font-size: 10px;
            }
            table.tableau-resume th { background-color: #e0e0e0; }

            table.tableau-discipline { width: 100%; border-collapse: collapse; margin-bottom: 10px; }
            table.tableau-discipline th, table.tableau-discipline td {
                border: 1px solid #333; padding: 5px; font-size: 9px;
            }
            table.tableau-discipline th { background-color: #e0e0e0; text-align: center; }

            .bloc-appreciation { margin-bottom: 8px; }
            .bloc-appreciation .texte-appreciation { margin: 3px 0 0; padding: 5px; border: 1px solid #999; min-height: 20px; }

            .bloc-decision { margin-bottom: 20px; padding: 6px; border: 1px solid #333; text-align: center; }

            table.tableau-signatures { width: 100%; margin-top: 30px; }
            table.tableau-signatures td { text-align: center; font-size: 9px; font-weight: bold; }
            .ligne-signature-espace td { height: 40px; }
            """;
    }
}