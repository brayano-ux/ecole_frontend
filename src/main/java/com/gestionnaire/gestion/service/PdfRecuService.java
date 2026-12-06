package com.gestionnaire.gestion.service;
import org.springframework.core.io.ClassPathResource;
import java.util.Base64;
import com.gestionnaire.gestion.entity.Paiement;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;

@Service
public class PdfRecuService {

    private final com.gestionnaire.gestion.repository.EtablissementRepository etablissementRepository;
    /** Version installable : pas de logo fourni par défaut, le nom de l'établissement est écrit en tête. */
    private final boolean modeBureau;

    public PdfRecuService(com.gestionnaire.gestion.repository.EtablissementRepository etablissementRepository,
                          org.springframework.core.env.Environment env) {
        this.etablissementRepository = etablissementRepository;
        this.modeBureau = java.util.Arrays.asList(env.getActiveProfiles()).contains("bureau");
    }

    public byte[] genererPdf(Paiement paiement) {
        String html = construireHtml(paiement);

        try (ByteArrayOutputStream os = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            builder.withHtmlContent(html, null);
            builder.toStream(os);
            builder.run();
            return os.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la génération du reçu PDF : " + e.getMessage(), e);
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


    private String chargerImageBase64(String cheminRessource) {
        try {
            ClassPathResource resource = new ClassPathResource(cheminRessource);
            byte[] bytes = resource.getInputStream().readAllBytes();
            return "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(bytes);
        } catch (Exception e) {
            return "";
        }
    }
    private String esc(Object valeur) {
        return valeur == null ? "" : esc(valeur.toString());
    }

    private String construireHtml(Paiement p) {
        String eleveNom = p.getEleve().getPrenom() + " " + p.getEleve().getNom();
        String dateFormatee = p.getDatePaiement().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        String numeroRecu = "REC-" + p.getId();
        String montantEnLettres = convertirEnLettres(p.getMontant().intValue());

        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>");
        html.append("<html>");
        html.append("<head>");
        html.append("<meta charset=\"UTF-8\"/>");
        html.append("<style>").append(css()).append("</style>");
        html.append("</head>");
        html.append("<body>");

        var etab = etablissementRepository.findById(1L).orElse(null);
        String logoBase64 = etab != null && etab.getLogo() != null && !etab.getLogo().isBlank()
                ? etab.getLogo()
                : (modeBureau ? "" : chargerImageBase64("images/image1.jpeg"));
        html.append("<div class=\"entete\">");
        if (!logoBase64.isEmpty()) {
            html.append("  <img src=\"").append(logoBase64).append("\" class=\"logo-entete-recu\" />");
        }
        if (modeBureau && etab != null) {
            html.append("  <p class=\"titre-recu\">").append(esc(etab.getNomFr())).append("</p>");
        }
        html.append("</div>");

        html.append("<p class=\"titre-recu\">REÇU DE PAIEMENT</p>");

        html.append("<table class=\"tableau-entete-recu\">");
        html.append("  <tr>");
        html.append("    <td><span class=\"label\">N° Reçu :</span> ").append(esc(numeroRecu)).append("</td>");
        html.append("    <td class=\"align-droite\"><span class=\"label\">Date :</span> ").append(esc(dateFormatee)).append("</td>");
        html.append("  </tr>");
        html.append("</table>");

        html.append("<table class=\"tableau-infos\">");
        html.append("  <tr>");
        html.append("    <td colspan=\"2\"><span class=\"label\">Reçu de :</span> ").append(esc(eleveNom)).append("</td>");
        html.append("  </tr>");
        html.append("  <tr>");
        html.append("    <td colspan=\"2\"><span class=\"label\">Motif :</span> ").append(esc(p.getMotif())).append("</td>");
        html.append("  </tr>");
        html.append("  <tr>");
        html.append("    <td><span class=\"label\">Mode de paiement :</span> ").append(esc(p.getModePaiement())).append("</td>");
        html.append("    <td class=\"align-droite\"><span class=\"label\">Date de paiement :</span> ").append(esc(dateFormatee)).append("</td>");
        html.append("  </tr>");
        html.append("</table>");

        html.append("<table class=\"tableau-montant\">");
        html.append("  <tr>");
        html.append("    <td class=\"label-montant\">Montant reçu</td>");
        html.append("    <td class=\"valeur-montant\">").append(esc(formaterMontant(p.getMontant()))).append(" FCFA</td>");
        html.append("  </tr>");
        html.append("</table>");

        html.append("<p class=\"montant-lettres\">Arrêté la présente somme à : <strong>")
                .append(esc(montantEnLettres)).append(" francs CFA</strong></p>");

        html.append("<table class=\"tableau-signatures\">");
        html.append("  <tr>");
        html.append("    <td>Le Caissier</td>");
        html.append("    <td>Le Chef d'Établissement</td>");
        html.append("  </tr>");
        html.append("  <tr class=\"ligne-signature-espace\">");
        html.append("    <td></td><td></td>");
        html.append("  </tr>");
        html.append("</table>");

        html.append("<p class=\"mention-bas\">Ce reçu fait foi de paiement. À conserver.</p>");

        html.append("</body>");
        html.append("</html>");

        return html.toString();
    }

    private String formaterMontant(Double montant) {
        long entier = montant.longValue();
        return String.format("%,d", entier).replace(",", " ");
    }

    private String convertirEnLettres(int nombre) {
        if (nombre == 0) return "zéro";

        String[] unites = {"", "un", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf",
                "dix", "onze", "douze", "treize", "quatorze", "quinze", "seize", "dix-sept", "dix-huit", "dix-neuf"};
        String[] dizaines = {"", "", "vingt", "trente", "quarante", "cinquante", "soixante", "soixante-dix", "quatre-vingt", "quatre-vingt-dix"};

        StringBuilder resultat = new StringBuilder();

        if (nombre >= 1000000) {
            int millions = nombre / 1000000;
            resultat.append(convertirMoinsDeMille(millions, unites, dizaines)).append(" million");
            if (millions > 1) resultat.append("s");
            resultat.append(" ");
            nombre %= 1000000;
        }

        if (nombre >= 1000) {
            int milliers = nombre / 1000;
            if (milliers == 1) {
                resultat.append("mille ");
            } else {
                resultat.append(convertirMoinsDeMille(milliers, unites, dizaines)).append(" mille ");
            }
            nombre %= 1000;
        }

        if (nombre > 0) {
            resultat.append(convertirMoinsDeMille(nombre, unites, dizaines));
        }

        return resultat.toString().trim();
    }

    private String convertirMoinsDeMille(int nombre, String[] unites, String[] dizaines) {
        StringBuilder resultat = new StringBuilder();

        if (nombre >= 100) {
            int centaines = nombre / 100;
            if (centaines > 1) resultat.append(unites[centaines]).append(" ");
            resultat.append("cent");
            if (centaines > 1 && nombre % 100 == 0) resultat.append("s");
            resultat.append(" ");
            nombre %= 100;
        }

        if (nombre >= 20) {
            int d = nombre / 10;
            int u = nombre % 10;
            resultat.append(dizaines[d]);
            if ((d == 7 || d == 9) && u > 0) {
                resultat.setLength(resultat.length() - dizaines[d].length());
                resultat.append(dizaines[d - 1]).append("-").append(unites[10 + u]);
            } else if (u == 1 && d != 8) {
                resultat.append("-et-un");
            } else if (u > 0) {
                resultat.append("-").append(unites[u]);
            } else if (d == 8) {
                resultat.append("s");
            }
        } else if (nombre > 0) {
            resultat.append(unites[nombre]);
        }

        return resultat.toString().trim();
    }

    private String css() {
        return """
            @page { size: A5; margin: 12mm; }
            body { font-family: Helvetica, Arial, sans-serif; font-size: 11px; color: #1a1a1a; }

            .entete { text-align: center; margin-bottom: 10px; }
            .nom-etablissement { font-weight: bold; font-size: 16px; margin: 2px 0; }
            .coordonnees { font-size: 9px; color: #555; margin: 0; }

            .titre-recu { text-align: center; font-weight: bold; font-size: 14px; text-transform: uppercase;
                border-top: 1px solid #333; border-bottom: 1px solid #333; padding: 6px 0; margin: 10px 0; }

            table.tableau-entete-recu { width: 100%; margin-bottom: 8px; }
            table.tableau-entete-recu td { font-size: 10px; padding: 2px 0; }
            .align-droite { text-align: right; }
            .label { font-weight: bold; }
.logo-entete-recu { width: 100%; max-height: 50px; object-fit: contain; }
            table.tableau-infos { width: 100%; border-collapse: collapse; margin-bottom: 10px; }
            table.tableau-infos td { padding: 4px; font-size: 10px; border: 1px solid #999; }

            table.tableau-montant { width: 100%; border-collapse: collapse; margin: 12px 0; }
            table.tableau-montant td { border: 2px solid #333; padding: 10px; font-size: 13px; }
            .label-montant { font-weight: bold; width: 50%; }
            .valeur-montant { font-weight: bold; text-align: right; color: #1e3a8a; font-size: 15px; }

            .montant-lettres { font-size: 10px; font-style: italic; margin: 10px 0 20px; }

            table.tableau-signatures { width: 100%; margin-top: 20px; }
            table.tableau-signatures td { text-align: center; font-size: 9px; font-weight: bold; }
            .ligne-signature-espace td { height: 35px; }

            .mention-bas { text-align: center; font-size: 8px; color: #777; margin-top: 15px; }
            """;
    }
}