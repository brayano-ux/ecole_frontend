package com.gestionnaire.gestion.service;

import com.gestionnaire.gestion.exception.Erreurs;
import com.gestionnaire.gestion.security.JwtService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Sauvegardes de la base, compressées en .sql.gz dans le dossier app.backup.dir.
 * - Version serveur (MySQL) : mysqldump.
 * - Version installable (base intégrée H2) : commande SCRIPT de H2, et restauration possible
 *   depuis une sauvegarde du dossier ou un fichier venu d'un autre poste.
 * Lancées selon app.backup.cron, au démarrage si la dernière date de plus de 20 h,
 * et à la demande par un administrateur. Seules les app.backup.conservation dernières sont gardées.
 */
@Service
public class SauvegardeService {

    private static final Logger log = LoggerFactory.getLogger(SauvegardeService.class);
    private static final DateTimeFormatter HORODATAGE = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    /** Instructions refusées dans un fichier à restaurer : elles pourraient lire/écrire des fichiers ou exécuter du code. */
    private static final List<String> INTERDITS = List.of("CREATE ALIAS", "CREATE TRIGGER", "CREATE LINKED", "LINK_SCHEMA",
            "RUNSCRIPT", "FILE_READ", "FILE_WRITE", "CSVREAD", "CSVWRITE", "CREATE USER", "ALTER USER", "SET PASSWORD");
    /** Lignes écrites par H2 lui-même dans une sauvegarde contenant de gros champs (PDF, images) : autorisées telles quelles. */
    private static final java.util.Set<String> LIGNES_H2 = java.util.Set.of(
            "CREATE ALIAS IF NOT EXISTS SYSTEM_COMBINE_CLOB FOR 'ORG.H2.COMMAND.DML.SCRIPTCOMMAND.COMBINECLOB';",
            "CREATE ALIAS IF NOT EXISTS SYSTEM_COMBINE_BLOB FOR 'ORG.H2.COMMAND.DML.SCRIPTCOMMAND.COMBINEBLOB';");
    private static final long TAILLE_MAX_IMPORT = 500L * 1024 * 1024;

    public record Sauvegarde(String nom, long taille, String date) {}

    private final boolean active;
    private final Path dossier;
    private final String mysqldump;
    private final int conservation;
    private final String jdbcUrl;
    private final String utilisateur;
    private final String motDePasse;
    private final DataSource dataSource;
    private final JwtService jwtService;

    public SauvegardeService(@Value("${app.backup.enabled:true}") boolean active,
                             @Value("${app.backup.dir}") String dossier,
                             @Value("${app.backup.mysqldump:}") String mysqldump,
                             @Value("${app.backup.conservation:30}") int conservation,
                             @Value("${spring.datasource.url}") String jdbcUrl,
                             @Value("${spring.datasource.username}") String utilisateur,
                             @Value("${spring.datasource.password:}") String motDePasse,
                             DataSource dataSource, JwtService jwtService) {
        this.active = active;
        this.dossier = Paths.get(dossier).toAbsolutePath().normalize();
        this.mysqldump = mysqldump;
        this.conservation = Math.max(1, conservation);
        this.jdbcUrl = jdbcUrl;
        this.utilisateur = utilisateur;
        this.motDePasse = motDePasse;
        this.dataSource = dataSource;
        this.jwtService = jwtService;
    }

    /** Base intégrée (version installable) ? */
    public boolean baseIntegree() {
        return jdbcUrl.startsWith("jdbc:h2:");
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

    /** Un poste éteint à l'heure prévue garde quand même une sauvegarde récente. */
    @EventListener(ApplicationReadyEvent.class)
    public void sauvegardeAuDemarrage() {
        if (!active) return;
        List<Sauvegarde> existantes = liste();
        try {
            if (!existantes.isEmpty()) {
                Instant derniere = Files.getLastModifiedTime(dossier.resolve(existantes.get(0).nom())).toInstant();
                if (Duration.between(derniere, Instant.now()).toHours() < 20) return;
            }
            sauvegardeAutomatique();
        } catch (IOException e) {
            log.warn("Sauvegarde au démarrage impossible : {}", e.getMessage());
        }
    }

    public synchronized Sauvegarde sauvegarder() {
        return baseIntegree() ? sauvegarderH2("ecole") : sauvegarderMysql();
    }

    // ------------------------------------------------------------------ H2

    private Sauvegarde sauvegarderH2(String prefixe) {
        try {
            Files.createDirectories(dossier);
            String nom = prefixe + "_" + LocalDateTime.now().format(HORODATAGE) + ".sql.gz";
            Path cible = dossier.resolve(nom);
            Path temporaire = dossier.resolve(nom + ".tmp");
            Path brut = dossier.resolve(nom + ".sql.tmp");
            try {
                try (Connection c = dataSource.getConnection(); Statement st = c.createStatement()) {
                    st.execute("SCRIPT TO '" + sql(brut) + "' CHARSET 'UTF-8'");
                }
                try (var in = Files.newInputStream(brut); var out = new GZIPOutputStream(Files.newOutputStream(temporaire))) {
                    in.transferTo(out);
                }
            } finally {
                Files.deleteIfExists(brut);
            }
            Files.move(temporaire, cible, StandardCopyOption.REPLACE_EXISTING);
            nettoyer();
            return decrire(cible);
        } catch (Exception e) {
            throw Erreurs.conflit("La sauvegarde a échoué : " + e.getMessage());
        }
    }

    /** Remplace toutes les données par celles d'une sauvegarde du dossier. */
    public synchronized Sauvegarde restaurer(String nom) {
        return restaurerFichier(fichier(nom));
    }

    /** Remplace toutes les données par celles d'un fichier .sql.gz envoyé (sauvegarde d'un autre poste). */
    public synchronized Sauvegarde importer(InputStream contenu) {
        exigerBaseIntegree();
        try {
            Files.createDirectories(dossier);
            Path recu = dossier.resolve("import_" + LocalDateTime.now().format(HORODATAGE) + ".sql.gz");
            Path temporaire = dossier.resolve(recu.getFileName() + ".tmp");
            long taille = Files.copy(contenu, temporaire, StandardCopyOption.REPLACE_EXISTING);
            if (taille > TAILLE_MAX_IMPORT) {
                Files.deleteIfExists(temporaire);
                throw Erreurs.invalide("Fichier trop volumineux.");
            }
            Files.move(temporaire, recu, StandardCopyOption.REPLACE_EXISTING);
            return restaurerFichier(recu);
        } catch (IOException e) {
            throw Erreurs.conflit("Import impossible : " + e.getMessage());
        }
    }

    private Sauvegarde restaurerFichier(Path fichier) {
        exigerBaseIntegree();
        verifierScript(fichier);
        // Filet de sécurité : l'état actuel est sauvegardé avant d'être remplacé
        Sauvegarde avant = sauvegarderH2("avant-restauration");
        try {
            executerScript(fichier);
        } catch (Exception e) {
            log.error("Restauration de {} échouée, retour à l'état précédent : {}", fichier.getFileName(), e.getMessage());
            try {
                executerScript(dossier.resolve(avant.nom()));
            } catch (Exception e2) {
                log.error("Retour à l'état précédent impossible : {}", e2.getMessage());
            }
            throw Erreurs.conflit("La restauration a échoué : le fichier n'est pas une sauvegarde valide de cette application. "
                    + "Les données précédentes ont été conservées.");
        }
        // Les comptes ont pu changer : toutes les connexions en cours doivent se reconnecter
        jwtService.revoquerTout();
        log.warn("Base restaurée depuis {} (état précédent sauvegardé dans {}).", fichier.getFileName(), avant.nom());
        return avant;
    }

    /** Vide la base puis rejoue le script (décompressé dans un fichier temporaire). */
    private void executerScript(Path fichierGz) throws Exception {
        Path brut = Files.createTempFile(dossier, "restauration", ".sql");
        try {
            try (var in = new GZIPInputStream(Files.newInputStream(fichierGz)); var out = Files.newOutputStream(brut)) {
                in.transferTo(out);
            }
            try (Connection c = dataSource.getConnection(); Statement st = c.createStatement()) {
                st.execute("DROP ALL OBJECTS");
                st.execute("RUNSCRIPT FROM '" + sql(brut) + "' CHARSET 'UTF-8'");
            }
        } finally {
            Files.deleteIfExists(brut);
        }
    }

    /** Refuse un fichier qui n'est pas une sauvegarde H2 ou qui contient des instructions dangereuses. */
    private void verifierScript(Path fichier) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                new GZIPInputStream(Files.newInputStream(fichier)), StandardCharsets.UTF_8))) {
            boolean tableUtilisateurs = false;
            String ligne;
            while ((ligne = r.readLine()) != null) {
                String haut = ligne.toUpperCase(Locale.ROOT);
                // Les données (INSERT) peuvent contenir n'importe quel texte saisi par les utilisateurs
                if (haut.startsWith("INSERT INTO") || haut.startsWith("(") || haut.startsWith("--")) continue;
                // Ligne écrite par H2 lui-même en tête de chaque sauvegarde (le compte interne existe déjà)
                if (haut.startsWith("CREATE USER IF NOT EXISTS \"SA\"") || LIGNES_H2.contains(haut.trim())) continue;
                for (String interdit : INTERDITS) {
                    if (haut.contains(interdit)) {
                        throw Erreurs.invalide("Fichier refusé : il contient une instruction non autorisée (" + interdit + ").");
                    }
                }
                if (haut.startsWith("CREATE") && haut.contains("TABLE") && haut.contains("\"USERS\"")) tableUtilisateurs = true;
            }
            if (!tableUtilisateurs) {
                throw Erreurs.invalide("Ce fichier n'est pas une sauvegarde de la version installable d'École Numérique.");
            }
        } catch (IOException e) {
            throw Erreurs.invalide("Ce fichier n'est pas une sauvegarde valide (.sql.gz).");
        }
    }

    private void exigerBaseIntegree() {
        if (!baseIntegree()) {
            throw Erreurs.conflit("La restauration depuis l'application n'est disponible que dans la version installable. "
                    + "Sur le serveur, restaurez avec les outils MySQL.");
        }
    }

    private static String sql(Path p) {
        return p.toAbsolutePath().toString().replace("'", "''");
    }

    // ------------------------------------------------------------------ MySQL

    private Sauvegarde sauvegarderMysql() {
        if (mysqldump == null || !Files.isRegularFile(Paths.get(mysqldump))) {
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

    // ------------------------------------------------------------------ dossier

    public List<Sauvegarde> liste() {
        if (!Files.isDirectory(dossier)) return List.of();
        try (Stream<Path> fichiers = Files.list(dossier)) {
            return fichiers.filter(p -> p.getFileName().toString().endsWith(".sql.gz"))
                    .sorted(Comparator.comparing((Path p) -> {
                        try { return Files.getLastModifiedTime(p).toInstant(); } catch (IOException e) { return Instant.EPOCH; }
                    }).reversed())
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

    /** Garde les app.backup.conservation fichiers les plus récents (sauvegardes, imports et « avant-restauration »). */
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
