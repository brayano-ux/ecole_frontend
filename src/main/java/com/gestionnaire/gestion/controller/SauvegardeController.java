package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.service.SauvegardeService;
import com.gestionnaire.gestion.service.SauvegardeService.Sauvegarde;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Sauvegardes de la base (réservé aux administrateurs, voir SecurityConfig). */
@RestController
@RequestMapping("/api/sauvegardes")
public class SauvegardeController {

    private final SauvegardeService service;

    public SauvegardeController(SauvegardeService service) {
        this.service = service;
    }

    @GetMapping
    public Map<String, Object> liste() {
        List<Sauvegarde> sauvegardes = service.liste();
        return Map.of("dossier", service.dossier(), "sauvegardes", sauvegardes);
    }

    @PostMapping
    public Sauvegarde sauvegarderMaintenant() {
        return service.sauvegarder();
    }

    @GetMapping("/{nom}")
    public ResponseEntity<Resource> telecharger(@PathVariable String nom) {
        Path fichier = service.fichier(nom);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fichier.getFileName() + "\"")
                .body(new FileSystemResource(fichier));
    }
}
