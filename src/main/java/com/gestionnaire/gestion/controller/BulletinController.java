package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.BulletinResponse;
import com.gestionnaire.gestion.dto.CompletBulletinRequest;
import com.gestionnaire.gestion.entity.Bulletin;
import com.gestionnaire.gestion.entity.Eleve;
import com.gestionnaire.gestion.repository.BulletinRepository;
import com.gestionnaire.gestion.repository.EleveRepository;
import com.gestionnaire.gestion.service.BulletinService;
import com.gestionnaire.gestion.service.PdfBulletinService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bulletins")
public class BulletinController {

    private final BulletinService bulletinService;
    private final PdfBulletinService pdfBulletinService;
    private final BulletinRepository bulletinRepository;
    private final EleveRepository eleveRepository;

    public BulletinController(
            BulletinService bulletinService,
            PdfBulletinService pdfBulletinService,
            BulletinRepository bulletinRepository,
            EleveRepository eleveRepository
    ) {
        this.bulletinService = bulletinService;
        this.pdfBulletinService = pdfBulletinService;
        this.bulletinRepository = bulletinRepository;
        this.eleveRepository = eleveRepository;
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
}