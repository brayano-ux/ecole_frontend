package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.PaiementRequest;
import com.gestionnaire.gestion.dto.PaiementResponse;
import com.gestionnaire.gestion.entity.Eleve;
import com.gestionnaire.gestion.entity.Paiement;
import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.repository.EleveRepository;
import com.gestionnaire.gestion.repository.PaiementRepository;
import com.gestionnaire.gestion.service.AnneeService;
import com.gestionnaire.gestion.service.PdfRecuService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/paiements")
public class PaiementController {

    private final PaiementRepository paiementRepository;
    private final EleveRepository eleveRepository;
    private final PdfRecuService pdfRecuService;
    private final AnneeService anneeService;

    public PaiementController(PaiementRepository paiementRepository, EleveRepository eleveRepository,
                              PdfRecuService pdfRecuService, AnneeService anneeService) {
        this.paiementRepository = paiementRepository;
        this.eleveRepository = eleveRepository;
        this.pdfRecuService = pdfRecuService;
        this.anneeService = anneeService;
    }

    @GetMapping
    public List<PaiementResponse> getAll() {
        return paiementRepository.findAll().stream()
                .sorted(Comparator.comparing(Paiement::getDatePaiement).reversed())
                .map(this::toResponse).toList();
    }

    @GetMapping("/{id}")
    public PaiementResponse getById(@PathVariable Long id) {
        return toResponse(trouver(id));
    }

    @GetMapping("/{id}/recu-pdf")
    public ResponseEntity<byte[]> generateRecuPdf(@PathVariable Long id) {
        byte[] pdfBytes = pdfRecuService.genererPdf(trouver(id));
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"recu-paiement-" + id + ".pdf\"")
                .body(pdfBytes);
    }

    @PostMapping
    public PaiementResponse create(@Valid @RequestBody PaiementRequest request) {
        Paiement paiement = new Paiement(eleve(request.eleveId()), request.montant(), request.motif().trim(),
                request.modePaiement().trim(), request.datePaiement());
        paiement.setAnneeScolaire(annee(request));
        return toResponse(paiementRepository.save(paiement));
    }

    @PutMapping("/{id}")
    public PaiementResponse update(@PathVariable Long id, @Valid @RequestBody PaiementRequest request) {
        Paiement paiement = trouver(id);
        paiement.setEleve(eleve(request.eleveId()));
        paiement.setMontant(request.montant());
        paiement.setMotif(request.motif().trim());
        paiement.setModePaiement(request.modePaiement().trim());
        paiement.setDatePaiement(request.datePaiement());
        paiement.setAnneeScolaire(annee(request));
        return toResponse(paiementRepository.save(paiement));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        paiementRepository.delete(trouver(id));
    }

    /** Année indiquée, sinon celle qui contient la date de paiement, sinon l'année courante. */
    private String annee(PaiementRequest request) {
        if (request.anneeScolaire() != null && !request.anneeScolaire().isBlank()) {
            return anneeService.libelle(request.anneeScolaire());
        }
        String duJour = AnneeService.libellePourDate(request.datePaiement());
        try {
            return anneeService.libelle(duJour);
        } catch (Exception e) {
            return anneeService.courante().getLibelle();
        }
    }

    private Eleve eleve(Long id) {
        return eleveRepository.findById(id).orElseThrow(() -> Erreurs.invalide("Élève introuvable."));
    }

    private Paiement trouver(Long id) {
        return paiementRepository.findById(id).orElseThrow(() -> Erreurs.introuvable("Paiement introuvable."));
    }

    private PaiementResponse toResponse(Paiement p) {
        return new PaiementResponse(
                p.getId(), p.getEleve().getId(),
                p.getEleve().getPrenom() + " " + p.getEleve().getNom(),
                p.getMontant(), p.getMotif(), p.getModePaiement(), p.getDatePaiement(), p.getAnneeScolaire()
        );
    }
}