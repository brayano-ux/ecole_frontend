package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.PaiementRequest;
import com.gestionnaire.gestion.dto.PaiementResponse;
import com.gestionnaire.gestion.entity.Eleve;
import com.gestionnaire.gestion.entity.Paiement;
import com.gestionnaire.gestion.repository.EleveRepository;
import com.gestionnaire.gestion.repository.PaiementRepository;
import com.gestionnaire.gestion.service.PdfRecuService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/paiements")
public class PaiementController {

    private final PaiementRepository paiementRepository;
    private final EleveRepository eleveRepository;
    private final PdfRecuService pdfRecuService;

    public PaiementController(PaiementRepository paiementRepository,
                              EleveRepository eleveRepository,
                              PdfRecuService pdfRecuService) {
        this.paiementRepository = paiementRepository;
        this.eleveRepository = eleveRepository;
        this.pdfRecuService = pdfRecuService;
    }

    @GetMapping
    public List<PaiementResponse> getAll() {
        return paiementRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @GetMapping("/{id}/recu-pdf")
    public ResponseEntity<byte[]> generateRecuPdf(@PathVariable Long id) {
        Paiement paiement = paiementRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Paiement introuvable avec l'ID : " + id));

        // APPEL CORRIGÉ : genererPdf au lieu de genererRecuPaiement
        byte[] pdfBytes = pdfRecuService.genererPdf(paiement);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"recu-paiement-" + id + ".pdf\"")
                .body(pdfBytes);
    }

    @PostMapping
    public PaiementResponse create(@RequestBody PaiementRequest request) {
        Eleve eleve = eleveRepository.findById(request.eleveId())
                .orElseThrow(() -> new RuntimeException("Élève introuvable"));

        Paiement paiement = new Paiement(eleve, request.montant(), request.motif(), request.modePaiement(), request.datePaiement());
        return toResponse(paiementRepository.save(paiement));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        paiementRepository.deleteById(id);
    }

    private PaiementResponse toResponse(Paiement p) {
        return new PaiementResponse(
                p.getId(),
                p.getEleve().getId(),
                p.getEleve().getPrenom() + " " + p.getEleve().getNom(),
                p.getMontant(),
                p.getMotif(),
                p.getModePaiement(),
                p.getDatePaiement()
        );
    }
}