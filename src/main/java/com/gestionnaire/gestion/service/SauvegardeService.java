package com.gestionnaire.gestion.service;

import com.gestionnaire.gestion.exception.Erreurs;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;

/**
 * Sauvegarde de la base avec mysqldump, compressée en .sql.gz dans le dossier app.backup.dir.
 * Lancée automatiquement selon app.backup.cron et à la demande par un administrateur.
 * Seules les app.backup.conservation dernières sauvegardes sont gardées.
 */
@Service
public class SauvegardeService {

    private static final Logger log = LoggerFactory.getLogger(SauvegardeService.class);
    private static final DateTimeFormatter HORODATAGE = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    public record Sauvegarde(String nom, long taille, String date) {}

    private final boolean active;
    private final Path dossier;
    private final String mysqldump;
    private final int conservation;
    private final String jdbcUrl;
    private final String utilisateur;
    private final String motDePasse;

    public SauvegardeService(@Value("${app.backup.enabled:true}") boolean active,
                             @Value("${app.backup.dir}") String dossier,
                             @Value("${app.backup.mysqldump}") String mysqldump,
                             @Value("${app.backup.conservation:30}") int conservation,
                             @Value("${spring.datasource.url}") String jdbcUrl,
                             @Value("${spring.datasource.username}") String utilisateur,
                             @Value("${spring.datasource.password:}") String motDePasse) {
        this.active = active;
        this.dossier = Paths.get(dossier).toAbsolutePath();
        this.mysqldump = mysqldump;
        this.conservation = Math.max(1, conservation);
        this.jdbcUrl = jdbcUrl;
        this.utilisateur = utilisateur;
        this.motDePasse = motDePasse;
    }

    @Scheduled(cron = "${app.backup.cron}")
    public void sauvegardeAutomatique() {
        if (!active) return;
        try {
            Sauvegarde s = sauvegarder();
            log.info("Sauvegarde automatique créée : {} ({} octets)", s.nom(), s.taille());
        } catch (Exception e) {
            log.error("Échec de la sauvegarde automatique : {}", e.getMessage());
        }
    }

    public synchronized Sauvegarde sauvegarder() {
        if (!Files.isRegularFile(Paths.get(mysqldump))) {
            throw Erreurs.conflit("mysqldump est introuvable (" + mysqldump + "). Renseignez MYSQLDUMP_PATH.");
        }
        Connexion c = connexion();
        try {
            Files.createDirectories(dossier);
            String nom = c.base() + "_" + LocalDateTime.now().format(HORODATAGE) + ".sql.gz";
            Path cible = dossier.resolve(nom);
            Path temporaire = dossier.resolve(nom + ".tmp");

            ProcessBuilder pb = new ProcessBuilder(mysqldump,
                    "--host=" + c.hote(), "--port=" + c.port(), "--user=" + utilisateur,
                    "--single-transaction", "--routines", "--default-character-set=utf8mb4", c.base());
            if (motDePasse != null && !motDePasse.isEmpty()) {
                pb.environment().put("MYSQL_PWD", motDePasse); // évite le mot de passe en ligne de commande
            }
            Path erreurs = Files.createTempFile("mysqldump", ".err");
            pb.redirectError(erreurs.toFile());
            Process process = pb.start();
            try (var in = process.getInputStream();
                 var out = new GZIPOutputStream(Files.newOutputStream(temporaire))) {
                in.transferTo(out);
            }
            if (!process.waitFor(10, TimeUnit.MINUTES) || process.exitValue() != 0) {
                process.destroyForcibly();
                String detail = Files.readString(erreurs).trim();
                Files.deleteIfExists(temporaire);
                Files.deleteIfExists(erreurs);
                throw Erreurs.conflit("La sauvegarde a échoué : " + (detail.isEmpty() ? "mysqldump s'est arrêté en erreur." : detail));
            }
            Files.deleteIfExists(erreurs);
            Files.move(temporaire, cible, StandardCopyOption.REPLACE_EXISTING);
            nettoyer();
            return decrire(cible);
        } catch (IOException e) {
            throw Erreurs.conflit("La sauvegarde a échoué : " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw Erreurs.conflit("La sauvegarde a été interrompue.");
        }
    }

    public List<Sauvegarde> liste() {
        if (!Files.isDirectory(dossier)) return List.of();
        try (Stream<Path> fichiers = Files.list(dossier)) {
            return fichiers.filter(p -> p.getFileName().toString().endsWith(".sql.gz"))
                    .sorted(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed())
                    .map(this::decrire).toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /** Chemin d'une sauvegarde existante ; refuse tout nom qui sortirait du dossier. */
    public Path fichier(String nom) {
        if (nom == null || !nom.matches("[A-Za-z0-9_.-]+\\.sql\\.gz")) {
            throw Erreurs.invalide("Nom de sauvegarde invalide.");
        }
        Path p = dossier.resolve(nom).normalize();
        if (!p.startsWith(dossier) || !Files.isRegularFile(p)) {
            throw Erreurs.introuvable("Sauvegarde introuvable.");
        }
        return p;
    }

    public String dossier() {
        return dossier.toString();
    }

    private void nettoyer() throws IOException {
        List<Sauvegarde> toutes = new ArrayList<>(liste());
        for (int i = conservation; i < toutes.size(); i++) {
            Files.deleteIfExists(dossier.resolve(toutes.get(i).nom()));
        }
    }

    private Sauvegarde decrire(Path p) {
        try {
            return new Sauvegarde(p.getFileName().toString(), Files.size(p),
                    Files.getLastModifiedTime(p).toInstant().toString());
        } catch (IOException e) {
            return new Sauvegarde(p.getFileName().toString(), 0, "");
        }
    }

    private record Connexion(String hote, int port, String base) {}

    /** Extrait hôte, port et base de jdbc:mysql://hote:port/base?... */
    private Connexion connexion() {
        URI uri = URI.create(jdbcUrl.substring("jdbc:".length()));
        String base = uri.getPath() == null ? "" : uri.getPath().replaceFirst("^/", "");
        if (base.isBlank()) throw Erreurs.conflit("Nom de base introuvable dans spring.datasource.url.");
        return new Connexion(uri.getHost() != null ? uri.getHost() : "localhost", uri.getPort() > 0 ? uri.getPort() : 3306, base);
    }
}
