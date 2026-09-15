package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.BulletinResponse;
import com.gestionnaire.gestion.dto.CompletBulletinRequest;
import com.gestionnaire.gestion.entity.Bulletin;
import com.gestionnaire.gestion.entity.Eleve;
import com.gestionnaire.gestion.entity.Inscription;
import com.gestionnaire.gestion.repository.BulletinRepository;
import com.gestionnaire.gestion.repository.EleveRepository;
import com.gestionnaire.gestion.repository.InscriptionRepository;
import com.gestionnaire.gestion.service.BulletinService;
import com.gestionnaire.gestion.service.PdfBulletinService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@RestController
@RequestMapping("/api/bulletins")
public class BulletinController {

    private final BulletinService bulletinService;
    private final PdfBulletinService pdfBulletinService;
    private final BulletinRepository bulletinRepository;
    private final EleveRepository eleveRepository;
    private final InscriptionRepository inscriptionRepository;

    public BulletinController(
            BulletinService bulletinService,
            PdfBulletinService pdfBulletinService,
            BulletinRepository bulletinRepository,
            EleveRepository eleveRepository,
            InscriptionRepository inscriptionRepository
    ) {
        this.bulletinService = bulletinService;
        this.pdfBulletinService = pdfBulletinService;
        this.bulletinRepository = bulletinRepository;
        this.eleveRepository = eleveRepository;
        this.inscriptionRepository = inscriptionRepository;
    }

    @GetMapping
    public BulletinResponse getBulletin(
            @RequestParam Long eleveId,
            @RequestParam String trimestre,
            @RequestParam String anneeScolaire
    ) {
        return bulletinService.genererBulletin(eleveId, trimestre, anneeScolaire);
    }

    @PostMapping("/generer-pdf")
    public ResponseEntity<byte[]> genererPdf(@RequestBody CompletBulletinRequest request) {
        BulletinResponse bulletinCalcule = bulletinService.genererBulletin(
                request.eleveId(), request.trimestre(), request.anneeScolaire()
        );

        Eleve eleve = eleveRepository.findById(request.eleveId())
                .orElseThrow(() -> new RuntimeException("Élève introuvable"));

        Bulletin bulletin = new Bulletin(
                eleve, request.trimestre(), request.anneeScolaire(),
                request.absencesJustifiees(), request.absencesNonJustifiees(), request.retards(),
                request.discipline(), request.appreciationGenerale(), request.decision()
        );

        byte[] pdf = pdfBulletinService.genererPdf(bulletinCalcule, bulletin);
        bulletin.setPdfData(pdf);
        bulletinRepository.save(bulletin);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "bulletin.pdf");

        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> telechargerPdf(@PathVariable Long id) {
        Bulletin bulletin = bulletinRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Bulletin introuvable"));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "bulletin.pdf");

        return ResponseEntity.ok().headers(headers).body(bulletin.getPdfData());
    }

    @GetMapping("/classe/{classeId}/pdf-lot")
    public ResponseEntity<byte[]> genererPdfClasse(
            @PathVariable Long classeId,
            @RequestParam String trimestre,
            @RequestParam String anneeScolaire
    ) throws IOException {
        List<Inscription> inscriptions = inscriptionRepository.findByClasseIdAndAnneeScolaire(classeId, anneeScolaire);

        ByteArrayOutputStream zipBuffer = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(zipBuffer)) {
            for (Inscription inscription : inscriptions) {
                Eleve eleve = inscription.getEleve();

                BulletinResponse bulletinCalcule = bulletinService.genererBulletin(
                        eleve.getId(), trimestre, anneeScolaire
                );

                Bulletin bulletin = new Bulletin(
                        eleve, trimestre, anneeScolaire,
                        0, 0, 0, "Aucune remarque.", "", "ADMIS(E) EN CLASSE SUPÉRIEURE"
                );

                byte[] pdf = pdfBulletinService.genererPdf(bulletinCalcule, bulletin);

                String nomFichier = "bulletin-" + eleve.getNom() + "-" + eleve.getPrenom() + ".pdf";
                zos.putNextEntry(new ZipEntry(nomFichier));
                zos.write(pdf);
                zos.closeEntry();
            }
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.valueOf("application/zip"));
        headers.setContentDispositionFormData("attachment", "bulletins-classe.zip");

        return ResponseEntity.ok().headers(headers).body(zipBuffer.toByteArray());
    }
}