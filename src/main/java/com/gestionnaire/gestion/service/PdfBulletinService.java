package com.gestionnaire.gestion.service;

import com.gestionnaire.gestion.dto.BulletinResponse;
import com.gestionnaire.gestion.entity.Bulletin;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Base64;

@Service
public class PdfBulletinService {

    private String logoBase64 = "";
    private String cachetBase64 = "";

    // Mettre en cache les images au démarrage du service
    @PostConstruct
    public void initImages() {
        this.logoBase64 = chargerImageBase64("images/image1.jpeg");
        this.cachetBase64 = chargerImageBase64("images/image2.jpeg");
    }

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

    private String chargerImageBase64(String cheminRessource) {
        try (InputStream is = new ClassPathResource(cheminRessource).getInputStream()) {
            byte[] bytes = is.readAllBytes();
            return "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(bytes);
        } catch (Exception e) {
            return "";
        }
    }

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
        if (b.matieres() != null) {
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
        html.append("<html><head><meta charset=\"UTF-8\"/>");
        html.append("<style>").append(css()).append("</style>");
        html.append("</head><body>");

        html.append("<div class=\"entete-etablissement\">");
        if (!logoBase64.isEmpty()) {
            html.append("  <img src=\"").append(logoBase64).append("\" class=\"logo-entete\" />");
        }
        html.append("</div>");

        html.append("<p class=\"titre-bulletin\">BULLETIN DE NOTES — ").append(esc(b.trimestre())).append("</p>");
        html.append("<p class=\"sous-titre\">Année scolaire ").append(esc(b.anneeScolaire())).append("</p>");

        html.append("<table class=\"tableau-infos\">");
        html.append("  <tr>");
        html.append("    <td><span class=\"label\">Nom et Prénom :</span> ").append(esc(b.eleveNomComplet())).append("</td>");
        html.append("    <td><span class=\"label\">Matricule :</span> ").append(esc(b.matricule())).append("</td>");
        html.append("  </tr><tr>");
        html.append("    <td><span class=\"label\">Sexe :</span> ").append(esc(b.sexe())).append("</td>");
        html.append("    <td><span class=\"label\">Né(e) le :</span> ").append(esc(dateNaissanceAffichee))
                .append(" à ").append(esc(b.lieuNaissance())).append("</td>");
        html.append("  </tr><tr>");
        html.append("    <td><span class=\"label\">Classe :</span> ").append(esc(b.classeNom())).append("</td>");
        html.append("    <td><span class=\"label\">Effectif classe :</span> ").append(esc(b.effectifClasse())).append("</td>");
        html.append("  </tr><tr>");
        html.append("    <td><span class=\"label\">Redoublant(e) :</span> ").append(esc(redoublantTexte)).append("</td>");
        html.append("    <td><span class=\"label\">Professeur Principal :</span> ").append(esc(b.professeurPrincipal())).append("</td>");
        html.append("  </tr>");
        html.append("</table>");

        html.append("<table class=\"tableau-notes\">");
        html.append("  <thead><tr>");
        html.append("      <th class=\"col-matiere\">Discipline</th>");
        html.append("      <th class=\"col-centre\">Note /20</th>");
        html.append("      <th class=\"col-centre\">Coef.</th>");
        html.append("      <th class=\"col-centre\">Total</th>");
        html.append("      <th class=\"col-centre\">Moy. classe</th>");
        html.append("      <th class=\"col-appreciation\">Appréciation</th>");
        html.append("      <th class=\"col-enseignant\">Enseignant(e)</th>");
        html.append("    </tr></thead>");
        html.append("  <tbody>").append(lignesMatieres);
        html.append("    <tr class=\"ligne-total\">");
        html.append("      <td colspan=\"2\"><strong>TOTAUX</strong></td>");
        html.append("      <td class=\"col-centre\"><strong>").append(esc(b.totalCoefficients())).append("</strong></td>");
        html.append("      <td class=\"col-centre\"><strong>").append(esc(b.totalPoints())).append("</strong></td>");
        html.append("      <td colspan=\"3\"></td>");
        html.append("    </tr></tbody>");
        html.append("</table>");

        html.append("<table class=\"tableau-resume\">");
        html.append("  <thead><tr>");
        html.append("      <th>Moyenne Générale</th><th>Rang</th><th>Moy. la plus forte</th><th>Moy. la plus faible</th><th>Moyenne de classe</th>");
        html.append("    </tr></thead>");
        html.append("  <tbody><tr>");
        html.append("      <td>").append(esc(b.moyenneGenerale())).append("/20</td>");
        html.append("      <td>").append(esc(b.rang())).append(" / ").append(esc(b.effectifClasse())).append("</td>");
        html.append("      <td>").append(esc(b.moyennePlusForte())).append("</td>");
        html.append("      <td>").append(esc(b.moyennePlusFaible())).append("</td>");
        html.append("      <td>").append(esc(b.moyenneClasse())).append("</td>");
        html.append("    </tr></tbody>");
        html.append("</table>");

        html.append("<table class=\"tableau-discipline\">");
        html.append("  <thead><tr>");
        html.append("      <th>Absences justifiées</th><th>Absences non justifiées</th><th>Retards</th><th>Discipline</th>");
        html.append("    </tr></thead>");
        html.append("  <tbody><tr>");
        html.append("      <td class=\"col-centre\">").append(absJust).append(" h</td>");
        html.append("      <td class=\"col-centre\">").append(absNonJust).append(" h</td>");
        html.append("      <td class=\"col-centre\">").append(retards).append("</td>");
        html.append("      <td>").append(esc(discipline)).append("</td>");
        html.append("    </tr></tbody>");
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
        html.append("    <td>Le Professeur Principal</td><td>Les Parents</td><td>Le Chef d'Établissement</td>");
        html.append("  </tr>");
        html.append("  <tr class=\"ligne-signature-espace\">");
        html.append("    <td></td>");
        html.append("    <td>").append(!cachetBase64.isEmpty() ? "<img src=\"" + cachetBase64 + "\" class=\"cachet-officiel\" />" : "").append("</td>");
        html.append("    <td></td>");
        html.append("  </tr>");
        html.append("</table>");

        html.append("</body></html>");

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
            @page { size: A4; margin: 12mm; }
            body { font-family: Helvetica, Arial, sans-serif; font-size: 10px; color: #1a1a1a; }

            .entete-etablissement { text-align: center; margin-bottom: 8px; }
            .logo-entete { max-height: 65px; max-width: 100%; }

            .titre-bulletin { text-align: center; font-weight: bold; font-size: 13px; text-transform: uppercase; margin: 8px 0 2px; }
            .sous-titre { text-align: center; font-size: 10px; margin: 0 0 8px; }

            table { width: 100%; border-collapse: collapse; }
            
            table.tableau-infos { margin-bottom: 8px; }
            table.tableau-infos td { padding: 3px 4px; font-size: 10px; border: 1px solid #999; }
            .label { font-weight: bold; }

            table.tableau-notes { margin-bottom: 8px; }
            table.tableau-notes th, table.tableau-notes td { border: 1px solid #333; padding: 4px; font-size: 9px; }
            table.tableau-notes th { background-color: #e0e0e0; font-weight: bold; text-align: center; }
            .col-matiere { width: 22%; }
            .col-centre { text-align: center; width: 8%; }
            .col-appreciation { width: 20%; }
            .col-enseignant { width: 18%; }
            .ligne-total { background-color: #f2f2f2; }

            table.tableau-resume { margin-bottom: 8px; }
            table.tableau-resume th, table.tableau-resume td { border: 1px solid #333; padding: 4px; text-align: center; font-size: 9.5px; }
            table.tableau-resume th { background-color: #e0e0e0; }

            table.tableau-discipline { margin-bottom: 8px; }
            table.tableau-discipline th, table.tableau-discipline td { border: 1px solid #333; padding: 4px; font-size: 9px; }
            table.tableau-discipline th { background-color: #e0e0e0; text-align: center; }

            .bloc-appreciation { margin-bottom: 6px; }
            .bloc-appreciation .texte-appreciation { margin: 2px 0 0; padding: 4px; border: 1px solid #999; height: 24px; }

            .bloc-decision { margin-bottom: 15px; padding: 5px; border: 1px solid #333; text-align: center; }

            table.tableau-signatures { margin-top: 15px; }
            table.tableau-signatures td { text-align: center; font-size: 9px; font-weight: bold; vertical-align: bottom; width: 33%; }
            .ligne-signature-espace td { height: 60px; }
            .cachet-officiel { max-width: 75px; max-height: 75px; }
            """;
    }
}