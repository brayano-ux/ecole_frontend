package com.gestionnaire.gestion;

import com.gestionnaire.gestion.entity.Etablissement;
import com.gestionnaire.gestion.repository.EtablissementRepository;
import com.gestionnaire.gestion.security.RecuperationAdmin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.io.InputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Properties;

/**
 * Serveur de l'école (version multi-postes) : un seul PC garde la base, les autres s'y connectent.
 * - démarré par Windows au démarrage (tâche planifiée, sans session ouverte) ;
 * - données dans %ProgramData%\EcoleNumerique (base, sauvegardes, journaux, clé de session) ;
 * - écoute sur le réseau local (port 18080 par défaut, réglable dans parametres.properties) ;
 * - répond aux postes qui cherchent le serveur (UDP, port suivant) ;
 * - s'arrête proprement quand le fichier « arreter » apparaît dans le dossier des données (mises à jour) ;
 * - donne un mot de passe provisoire à l'administrateur quand le fichier « reinitialiser-admin » apparaît
 *   (secours, fichier créé par un administrateur Windows du PC serveur) ;
 * - au premier démarrage, reprend la base de la version « un poste » si l'installateur l'a signalée.
 */
public final class Serveur {

    public static final int PORT_DEFAUT = 18080;
    /** Question envoyée par les postes et début de la réponse du serveur. */
    static final String QUESTION = "ECOLE-NUMERIQUE?1";
    static final String REPONSE = "ECOLE-NUMERIQUE!1";

    private static final Logger log = LoggerFactory.getLogger(Serveur.class);

    private static Path donnees;
    private static FileLock verrou;
    private static ConfigurableApplicationContext contexte;
    private static volatile boolean arret;

    private Serveur() {}

    public static boolean estDemande(String[] args) {
        return List.of(args).contains("--serveur");
    }

    public static void lancer(String[] args) throws Exception {
        donnees = dossierDonnees();
        Files.createDirectories(donnees);
        Files.deleteIfExists(donnees.resolve("arreter"));
        if (!prendreVerrou()) {
            System.err.println("Le serveur École Numérique tourne déjà sur ce PC (" + donnees + ").");
            System.exit(0);
            return;
        }
        int port = port();
        reprendreAncienneBase();

        System.setProperty("spring.profiles.active", "bureau,serveur");
        System.setProperty("app.donnees", donnees.toString().replace('\\', '/'));
        System.setProperty("server.port", String.valueOf(port));
        System.setProperty("app.jwt.secret", cleSession());

        SpringApplication app = new SpringApplication(GestionApplication.class);
        app.setHeadless(true);
        contexte = app.run(args);
        log.info("Serveur École Numérique prêt sur le port {} (données : {})", port, donnees);

        demarrerReponseAuxPostes(port);
        surveillerArret();
    }

    // ------------------------------------------------------------------ données

    static Path dossierDonnees() {
        String force = System.getProperty("app.donnees");
        if (force != null && !force.isBlank()) return Paths.get(force).toAbsolutePath();
        String commun = System.getenv("ProgramData");
        if (commun == null || commun.isBlank()) commun = "C:\\ProgramData";
        return Paths.get(commun, "EcoleNumerique");
    }

    private static boolean prendreVerrou() throws IOException {
        FileChannel canal = FileChannel.open(donnees.resolve("instance.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            verrou = canal.tryLock();
        } catch (OverlappingFileLockException e) {
            verrou = null;
        }
        if (verrou == null) {
            canal.close();
            return false;
        }
        return true;
    }

    /** Port d'écoute : parametres.properties (port=...) dans le dossier des données, sinon 18080. */
    static int port() {
        String force = System.getProperty("app.port");
        if (force != null && force.matches("\\d{2,5}")) return Integer.parseInt(force);
        Path fichier = donnees.resolve("parametres.properties");
        if (Files.isRegularFile(fichier)) {
            Properties p = new Properties();
            try (InputStream in = Files.newInputStream(fichier)) {
                p.load(in);
                String v = p.getProperty("port", "").trim();
                if (v.matches("\\d{2,5}")) return Integer.parseInt(v);
            } catch (IOException e) {
                System.err.println("parametres.properties illisible : " + e.getMessage());
            }
        }
        return PORT_DEFAUT;
    }

    /**
     * L'installateur écrit dans « ancienne-base.txt » le dossier des données de la version « un poste ».
     * Si le serveur n'a pas encore de base, on y copie l'ancienne base et ses sauvegardes,
     * dès que l'ancienne application est fermée (son verrou est libre).
     */
    private static void reprendreAncienneBase() throws Exception {
        Path indication = donnees.resolve("ancienne-base.txt");
        if (!Files.isRegularFile(indication)) return;
        Path base = donnees.resolve("base");
        if (Files.isRegularFile(base.resolve("ecole.mv.db"))) {
            Files.move(indication, donnees.resolve("ancienne-base.ignoree.txt"), StandardCopyOption.REPLACE_EXISTING);
            return;
        }
        // l'installateur peut écrire le fichier en UTF-8 avec BOM
        Path ancien = Paths.get(Files.readString(indication, StandardCharsets.UTF_8).replace("\uFEFF", "").trim());
        if (!Files.isRegularFile(ancien.resolve("base").resolve("ecole.mv.db"))) {
            Files.move(indication, donnees.resolve("ancienne-base.introuvable.txt"), StandardCopyOption.REPLACE_EXISTING);
            return;
        }
        // Attendre que l'ancienne application soit fermée (elle tient son verrou tant qu'elle tourne)
        for (int essai = 0; ; essai++) {
            try (FileChannel canal = FileChannel.open(ancien.resolve("instance.lock"),
                    StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                 FileLock l = canal.tryLock()) {
                if (l != null) {
                    copier(ancien.resolve("base"), base);
                    if (Files.isDirectory(ancien.resolve("sauvegardes"))) {
                        copier(ancien.resolve("sauvegardes"), donnees.resolve("sauvegardes"));
                    }
                    break;
                }
            } catch (OverlappingFileLockException ignored) {
            }
            if (essai % 12 == 0) {
                System.err.println("En attente de la fermeture de l'ancienne version (" + ancien + ") pour reprendre sa base…");
            }
            Thread.sleep(5000);
        }
        Files.move(indication, donnees.resolve("ancienne-base.reprise.txt"), StandardCopyOption.REPLACE_EXISTING);
        System.out.println("Base de la version « un poste » reprise depuis " + ancien);
    }

    private static void copier(Path source, Path cible) throws IOException {
        Files.walkFileTree(source, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Files.createDirectories(cible.resolve(source.relativize(dir).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.copy(file, cible.resolve(source.relativize(file).toString()), StandardCopyOption.REPLACE_EXISTING);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /** Clé de signature des sessions, propre à ce serveur. */
    private static String cleSession() throws IOException {
        Path fichier = donnees.resolve("securite").resolve("cle-session.txt");
        if (Files.isRegularFile(fichier)) {
            String cle = Files.readString(fichier, StandardCharsets.UTF_8).trim();
            if (cle.length() >= 43) return cle;
        }
        Files.createDirectories(fichier.getParent());
        byte[] octets = new byte[48];
        new SecureRandom().nextBytes(octets);
        String cle = Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
        Files.writeString(fichier, cle, StandardCharsets.UTF_8);
        return cle;
    }

    // ------------------------------------------------------------------ postes et arrêt

    /** Répond « ECOLE-NUMERIQUE!1;port;nom de l'établissement » aux postes qui cherchent le serveur. */
    private static void demarrerReponseAuxPostes(int port) {
        Thread t = new Thread(() -> {
            try (DatagramSocket socket = new DatagramSocket(null)) {
                socket.setReuseAddress(true);
                socket.bind(new InetSocketAddress(port + 1));
                byte[] tampon = new byte[256];
                while (!arret) {
                    DatagramPacket question = new DatagramPacket(tampon, tampon.length);
                    socket.receive(question);
                    String texte = new String(question.getData(), 0, question.getLength(), StandardCharsets.UTF_8).trim();
                    if (!QUESTION.equals(texte)) continue;
                    String nom = nomEtablissement().replace(';', ',');
                    byte[] reponse = (REPONSE + ";" + port + ";" + nom).getBytes(StandardCharsets.UTF_8);
                    socket.send(new DatagramPacket(reponse, reponse.length, question.getSocketAddress()));
                }
            } catch (IOException e) {
                if (!arret) log.warn("Les postes ne pourront pas trouver le serveur automatiquement (port UDP {}) : {}",
                        port + 1, e.getMessage());
            }
        }, "reponse-aux-postes");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Le fichier « reinitialiser-admin » contient éventuellement l'email du compte visé.
     * Le résultat va dans securite\reinitialisation-admin.txt du dossier des données.
     * Utilisé par le serveur (multi-postes) et par la version « un poste » (Bureau).
     */
    static void reinitialiserAdmin(Path dossier, ConfigurableApplicationContext ctx, Path demande) {
        Path resultat = dossier.resolve("securite").resolve("reinitialisation-admin.txt");
        String texte;
        try {
            String email = Files.readString(demande, StandardCharsets.UTF_8).replace("\uFEFF", "").trim();
            Files.deleteIfExists(demande);
            RecuperationAdmin.Resultat r = ctx.getBean(RecuperationAdmin.class).reinitialiser(email);
            texte = "email=" + r.email() + "\nnom=" + r.nom() + "\nmotDePasse=" + r.motDePasse() + "\n";
        } catch (IllegalArgumentException e) {
            texte = "erreur=" + e.getMessage() + "\n";
        } catch (Exception e) {
            log.error("Réinitialisation du mot de passe administrateur impossible", e);
            texte = "erreur=Réinitialisation impossible : " + e.getMessage() + "\n";
        }
        try {
            Files.deleteIfExists(demande);
            Files.createDirectories(resultat.getParent());
            Path temporaire = resultat.resolveSibling("reinitialisation-admin.tmp");
            Files.writeString(temporaire, texte, StandardCharsets.UTF_8);
            Files.move(temporaire, resultat, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            log.error("Résultat de la réinitialisation non écrit", e);
        }
    }

    private static String nomEtablissement() {
        try {
            return contexte.getBean(EtablissementRepository.class).findById(1L)
                    .map(Etablissement::getNomFr).filter(n -> !n.isBlank()).orElse("École Numérique");
        } catch (Exception e) {
            return "École Numérique";
        }
    }

    /**
     * Arrêt propre demandé par l'installateur (mise à jour, désinstallation) : fichier « arreter ».
     * Surveille aussi les demandes de secours « reinitialiser-admin ».
     */
    private static void surveillerArret() throws InterruptedException {
        Path demande = donnees.resolve("arreter");
        Path secours = donnees.resolve("reinitialiser-admin");
        while (!Files.exists(demande)) {
            if (Files.exists(secours)) reinitialiserAdmin(donnees, contexte, secours);
            Thread.sleep(2000);
        }
        arret = true;
        log.info("Arrêt demandé : fermeture du serveur.");
        try {
            SpringApplication.exit(contexte);
        } finally {
            try {
                Files.deleteIfExists(demande);
                if (verrou != null) verrou.release();
            } catch (IOException ignored) {
            }
            System.exit(0);
        }
    }
}
