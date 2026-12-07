package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.BulletinDtos.BulletinInfos;
import com.gestionnaire.gestion.dto.BulletinDtos.DecisionsRequest;
import com.gestionnaire.gestion.dto.BulletinDtos.LigneDecision;
import com.gestionnaire.gestion.dto.BulletinResponse;
import com.gestionnaire.gestion.dto.CompletBulletinRequest;
import com.gestionnaire.gestion.entity.Bulletin;
import com.gestionnaire.gestion.entity.Inscription;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.BulletinRepository;
import com.gestionnaire.gestion.repository.InscriptionRepository;
import com.gestionnaire.gestion.service.AnneeService;
import com.gestionnaire.gestion.service.BulletinService;
import com.gestionnaire.gestion.service.PdfBulletinService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@RestController
@RequestMapping("/api/bulletins")
public class BulletinController {

    private final BulletinService bulletinService;
    private final PdfBulletinService pdfBulletinService;
    private final BulletinRepository bulletinRepository;
    private final InscriptionRepository inscriptionRepository;
    private final AnneeService anneeService;

    public BulletinController(BulletinService bulletinService, PdfBulletinService pdfBulletinService,
                              BulletinRepository bulletinRepository, InscriptionRepository inscriptionRepository,
                              AnneeService anneeService) {
        this.bulletinService = bulletinService;
        this.pdfBulletinService = pdfBulletinService;
        this.bulletinRepository = bulletinRepository;
        this.inscriptionRepository = inscriptionRepository;
        this.anneeService = anneeService;
    }

    @GetMapping
    public BulletinResponse getBulletin(@RequestParam Long eleveId, @RequestParam String trimestre,
                                        @RequestParam(required = false) String anneeScolaire) {
        return bulletinService.genererBulletin(eleveId, trimestre, anneeScolaire);
    }

    /** Infos du conseil de classe enregistrées (ou absences relevées si rien n'est encore enregistré). */
    @GetMapping("/infos")
    public BulletinInfos getInfos(@RequestParam Long eleveId, @RequestParam String trimestre,
                                  @RequestParam(required = false) String anneeScolaire) {
        return bulletinService.infos(eleveId, trimestre, anneeScolaire);
    }

    @PutMapping("/infos")
    public BulletinInfos enregistrerInfos(@Valid @RequestBody CompletBulletinRequest request) {
        Bulletin b = bulletinService.enregistrerInfos(request);
        return bulletinService.infos(b.getEleve().getId(), b.getTrimestre(), b.getAnneeScolaire());
    }

    /** Enregistre les infos puis génère le PDF (le bulletin existant est mis à jour, jamais dupliqué). */
    @PostMapping("/generer-pdf")
    @Transactional
    public ResponseEntity<byte[]> genererPdf(@Valid @RequestBody CompletBulletinRequest request) {
        String modele = PdfBulletinService.modele(request.modele());
        BulletinResponse calcule = bulletinService.genererBulletin(request.eleveId(), request.trimestre(), request.anneeScolaire());
        Bulletin bulletin = bulletinService.enregistrerInfos(request);
        byte[] pdf = pdfBulletinService.genererPdf(calcule, bulletin, modele);
        bulletin.setPdfData(pdf);
        bulletinRepository.save(bulletin);
        return pdf(pdf, "bulletin.pdf", "application/pdf");
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> telechargerPdf(@PathVariable Long id) {
        Bulletin bulletin = bulletinRepository.findById(id)
                .orElseThrow(() -> Erreurs.introuvable("Bulletin introuvable."));
        if (bulletin.getPdfData() == null) {
            throw Erreurs.introuvable("Le PDF de ce bulletin n'a pas encore été généré.");
        }
        return pdf(bulletin.getPdfData(), "bulletin.pdf", "application/pdf");
    }

    /** Bulletins de toute une classe dans un ZIP, avec les infos et décisions enregistrées pour chaque élève. */
    @GetMapping("/classe/{classeId}/pdf-lot")
    public ResponseEntity<byte[]> genererPdfClasse(@PathVariable Long classeId, @RequestParam String trimestre,
                                                   @RequestParam(required = false) String anneeScolaire,
                                                   @RequestParam(required = false) String modele) throws IOException {
        String choix = PdfBulletinService.modele(modele);
        String annee = anneeService.libelle(anneeScolaire);
        List<Inscription> inscriptions = inscriptionRepository.findByClasseIdAndAnneeScolaire(classeId, annee);
        if (inscriptions.isEmpty()) {
            throw Erreurs.introuvable("Aucun élève inscrit dans cette classe pour " + annee + ".");
        }

        ByteArrayOutputStream zipBuffer = new ByteArrayOutputStream();
        BulletinService.Cache cache = new BulletinService.Cache();
        try (ZipOutputStream zos = new ZipOutputStream(zipBuffer)) {
            for (Inscription inscription : inscriptions) {
                var eleve = inscription.getEleve();
                BulletinResponse calcule = bulletinService.genererBulletin(eleve.getId(), trimestre, annee, cache);
                Bulletin infos = bulletinService.bulletinOuParDefaut(eleve, trimestre, annee);
                byte[] pdf = pdfBulletinService.genererPdf(calcule, infos, choix);
                String nomFichier = ("bulletin-" + eleve.getNom() + "-" + eleve.getPrenom() + "-" + eleve.getId() + ".pdf")
                        .replaceAll("[\\\\/:*?\"<>|]", "_");
                zos.putNextEntry(new ZipEntry(nomFichier));
                zos.write(pdf);
                zos.closeEntry();
            }
        }
        return pdf(zipBuffer.toByteArray(), "bulletins-classe.zip", "application/zip");
    }

    /** Moyennes, rangs et décisions de fin de trimestre / d'année pour une classe. */
    @GetMapping("/decisions")
    public List<LigneDecision> decisions(@RequestParam Long classeId, @RequestParam String trimestre,
                                         @RequestParam(required = false) String anneeScolaire) {
        return bulletinService.decisions(classeId, trimestre, anneeScolaire);
    }

    @PutMapping("/decisions")
    public List<LigneDecision> enregistrerDecisions(@Valid @RequestBody DecisionsRequest request) {
        Map<Long, String> decisions = new LinkedHashMap<>();
        if (request.decisions() != null) {
            request.decisions().forEach(d -> decisions.put(d.eleveId(), d.decision()));
        }
        bulletinService.enregistrerDecisions(request.classeId(), request.trimestre(), request.anneeScolaire(), decisions);
        return bulletinService.decisions(request.classeId(), request.trimestre(), request.anneeScolaire());
    }

    private ResponseEntity<byte[]> pdf(byte[] contenu, String nom, String type) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.valueOf(type));
        headers.setContentDispositionFormData("attachment", nom);
        return ResponseEntity.ok().headers(headers).body(contenu);
    }
}
