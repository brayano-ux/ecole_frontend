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
            throw new RuntimeException("Erreur lors de la génération du PDF", e);
        }
    }

    private String construireHtml(BulletinResponse b, Bulletin c) {
        StringBuilder lignesMatieres = new StringBuilder();
        for (BulletinResponse.LigneMatiere m : b.matieres()) {
            lignesMatieres.append("<tr>")
                    .append("<td>").append(m.matiere()).append("</td>")
                    .append("<td style='text-align:center'>").append(m.note()).append("</td>")
                    .append("<td style='text-align:center'>").append(m.coefficient()).append("</td>")
                    .append("<td style='text-align:center'>").append(m.total()).append("</td>")
                    .append("<td style='text-align:center'>").append(m.moyenneClasseMatiere()).append("</td>")
                    .append("<td>").append(m.appreciation()).append("</td>")
                    .append("<td>").append(m.enseignant()).append("</td>")
                    .append("</tr>");
        }

        return """
            <html>
            <head>
            <meta charset="UTF-8"/>
            <style>
                @page {
                    size: A4;
                    margin: 20mm 15mm 25mm 15mm;
                }
                body {
                    font-family: 'Helvetica', 'Arial', sans-serif;
                    font-size: 11px;
                    color: #222;
                    margin: 0;
                    padding: 0;
                }
                .header {
                    text-align: center;
                    border-bottom: 3px double #2c3e50;
                    padding-bottom: 8px;
                    margin-bottom: 15px;
                }
                .header .devise {
                    font-style: italic;
                    font-size: 10px;
                    margin: 2px 0;
                }
                .header .ecole {
                    font-size: 16px;
                    font-weight: bold;
                    color: #2c3e50;
                    margin: 4px 0;
                }
                .titre {
                    text-align: center;
                    font-weight: bold;
                    font-size: 15px;
                    margin: 18px 0 12px 0;
                    text-transform: uppercase;
                    background-color: #ecf0f1;
                    padding: 6px;
                    border-radius: 4px;
                }
                .infos {
                    width: 100%%;
                    margin-bottom: 18px;
                    border-collapse: collapse;
                }
                .infos td {
                    padding: 4px 8px;
                    font-size: 10.5px;
                    vertical-align: top;
                }
                table.notes {
                    width: 100%%;
                    border-collapse: collapse;
                    margin-bottom: 15px;
                    page-break-inside: avoid;
                }
                table.notes th, table.notes td {
                    border: 1px solid #555;
                    padding: 6px 4px;
                    font-size: 10px;
                    vertical-align: middle;
                }
                table.notes th {
                    background-color: #2c3e50;
                    color: white;
                    font-weight: 600;
                    text-transform: uppercase;
                }
                table.notes tbody tr:nth-child(even) {
                    background-color: #f8f9fa;
                }
                table.notes tbody tr:nth-child(odd) {
                    background-color: #ffffff;
                }
                .totaux {
                    font-weight: bold;
                    background-color: #d5dbdb !important;
                }
                .summary {
                    width: 100%%;
                    border-collapse: collapse;
                    margin-bottom: 15px;
                    page-break-inside: avoid;
                }
                .summary th, .summary td {
                    border: 1px solid #555;
                    padding: 6px;
                    text-align: center;
                    font-size: 10px;
                }
                .summary th {
                    background-color: #34495e;
                    color: white;
                }
                .summary td {
                    background-color: #f2f4f4;
                }
                .footer-section {
                    margin-top: 15px;
                    font-size: 10px;
                }
                .footer-section p {
                    margin: 6px 0;
                }
                .signatures {
                    width: 100%%;
                    margin-top: 45px;
                }
                .signatures td {
                    text-align: center;
                    font-size: 10px;
                    width: 33%%;   /* <-- correction ici : 33%% au lieu de 33% */
                    padding-top: 15px;
                    border-top: 1px solid #333;
                }
            </style>
            </head>
            <body>
                <div class="header">
                    <div class="ecole">ÉCOLE NUMÉRIQUE</div>
                    <div class="devise">Paix – Travail – Patrie</div>
                    <div style="font-size:9px; margin-top:4px;">RÉPUBLIQUE DU CAMEROUN</div>
                </div>

                <div class="titre">Bulletin de notes — %s</div>

                <table class="infos">
                    <tr>
                        <td><strong>Nom &amp; Prénom :</strong> %s</td>
                        <td><strong>Matricule :</strong> %s</td>
                    </tr>
                    <tr>
                        <td><strong>Sexe :</strong> %s</td>
                        <td><strong>Né(e) le :</strong> %s à %s</td>
                    </tr>
                    <tr>
                        <td><strong>Classe :</strong> %s</td>
                        <td><strong>Effectif :</strong> %d</td>
                    </tr>
                    <tr>
                        <td><strong>Redoublant(e) :</strong> %s</td>
                        <td><strong>Prof. Principal :</strong> %s</td>
                    </tr>
                </table>

                <table class="notes">
                    <thead>
                        <tr>
                            <th>Discipline</th>
                            <th>Note /20</th>
                            <th>Coef.</th>
                            <th>Total</th>
                            <th>Moy. classe</th>
                            <th>Appréciation</th>
                            <th>Enseignant(e)</th>
                        </tr>
                    </thead>
                    <tbody>
                        %s
                        <tr class="totaux">
                            <td colspan="2"><strong>TOTAUX</strong></td>
                            <td style="text-align:center"><strong>%d</strong></td>
                            <td style="text-align:center"><strong>%s</strong></td>
                            <td colspan="3"></td>
                        </tr>
                    </tbody>
                </table>

                <table class="summary">
                    <tr>
                        <th>Moyenne Générale</th>
                        <th>Rang</th>
                        <th>Moy. la plus forte</th>
                        <th>Moy. la plus faible</th>
                        <th>Moyenne de classe</th>
                    </tr>
                    <tr>
                        <td>%s/20</td>
                        <td>%d / %d</td>
                        <td>%s</td>
                        <td>%s</td>
                        <td>%s</td>
                    </tr>
                </table>

                <div class="footer-section">
                    <p><strong>Absences justifiées :</strong> %dh &#160;&#160; <strong>Absences non justifiées :</strong> %dh &#160;&#160; <strong>Retards :</strong> %d</p>
                    <p><strong>Discipline :</strong> %s</p>
                    <p><strong>Appréciation générale du Conseil de Classe :</strong><br/>%s</p>
                    <p><strong>Décision du Conseil de Classe :</strong> %s</p>
                </div>

                <table class="signatures">
                    <tr>
                        <td>Le Professeur Principal</td>
                        <td>Les Parents</td>
                        <td>Le Chef d'Établissement</td>
                    </tr>
                </table>
            </body>
            </html>
            """.formatted(
                b.trimestre(),
                b.eleveNomComplet(), b.matricule(),
                b.sexe(), b.dateNaissance(), b.lieuNaissance(),
                b.classeNom(), b.effectifClasse(),
                Boolean.TRUE.equals(b.redoublant()) ? "Oui" : "Non", b.professeurPrincipal(),
                lignesMatieres.toString(),
                b.totalCoefficients(), b.totalPoints(),
                b.moyenneGenerale(), b.rang(), b.effectifClasse(),
                b.moyennePlusForte(), b.moyennePlusFaible(), b.moyenneClasse(),
                c != null ? c.getAbsencesJustifiees() : 0,
                c != null ? c.getAbsencesNonJustifiees() : 0,
                c != null ? c.getRetards() : 0,
                c != null && c.getDiscipline() != null ? c.getDiscipline() : "Aucune remarque.",
                c != null && c.getAppreciationGenerale() != null ? c.getAppreciationGenerale() : "",
                c != null && c.getDecision() != null ? c.getDecision() : ""
        );
    }
}