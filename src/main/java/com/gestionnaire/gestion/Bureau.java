package com.gestionnaire.gestion;

import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;

/**
 * Lanceur de la version installable (un poste, une base) :
 * - une seule instance par utilisateur ; un second lancement rouvre simplement la fenêtre ;
 * - données dans %LOCALAPPDATA%\EcoleNumerique (base, sauvegardes, journaux, clé de session) ;
 * - serveur uniquement sur 127.0.0.1, sur un port libre ;
 * - fenêtre Edge en mode application, icône dans la zone de notification (Ouvrir / Quitter) ;
 * - secours « Débloquer le compte administrateur » : fichier « reinitialiser-admin » dans le dossier des données.
 */
public final class Bureau {

    public static final String NOM = "École Numérique";
    private static final int PORT_PREFERE = 18080;

    private static Path donnees;
    private static FileLock verrou;
    private static ConfigurableApplicationContext contexte;
    private static String adresse;

    private Bureau() {}

    /** Mode bureau demandé par l'argument --bureau (ajouté par l'installateur) ou -Dapp.mode=bureau. */
    public static boolean estDemande(String[] args) {
        return List.of(args).contains("--bureau") || "bureau".equals(System.getProperty("app.mode"));
    }

    public static void lancer(String[] args) {
        System.setProperty("java.awt.headless", "false");
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        JWindow ecran = null;
        try {
            donnees = dossierDonnees();
            Files.createDirectories(donnees);

            if (!prendreVerrou()) {
                // Déjà lancé : on rouvre la fenêtre de l'instance existante
                String url = attendreAdresseExistante();
                if (url != null) ouvrirFenetre(url, false);
                else message("L'application est déjà en cours de démarrage. Patientez quelques secondes.", false);
                System.exit(0);
                return;
            }
            Files.deleteIfExists(donnees.resolve("adresse.txt"));
            ecran = ecranDemarrage();

            int port = portLibre();
            System.setProperty("spring.profiles.active", "bureau");
            System.setProperty("app.donnees", donnees.toString().replace('\\', '/'));
            System.setProperty("server.port", String.valueOf(port));
            System.setProperty("app.jwt.secret", cleSession());

            SpringApplication app = new SpringApplication(GestionApplication.class);
            app.setHeadless(false);
            contexte = app.run(args);

            adresse = "http://127.0.0.1:" + port + "/";
            Files.writeString(donnees.resolve("adresse.txt"), adresse, StandardCharsets.UTF_8);
            iconeNotification();
            surveillerSecours();
            ecran.dispose();
            ouvrirFenetre(adresse, true);
        } catch (Throwable t) {
            if (ecran != null) ecran.dispose();
            message("Le démarrage a échoué :\n" + causeRacine(t)
                    + "\n\nDétails dans : " + (donnees != null ? donnees.resolve("journaux") : "le journal"), true);
            System.exit(1);
        }
    }

    /** Traite les demandes « reinitialiser-admin » du raccourci de secours (vérification toutes les 2 s). */
    private static void surveillerSecours() {
        Path demande = donnees.resolve("reinitialiser-admin");
        Thread t = new Thread(() -> {
            while (true) {
                try {
                    if (Files.exists(demande)) Serveur.reinitialiserAdmin(donnees, contexte, demande);
                    Thread.sleep(2000);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }, "secours-admin");
        t.setDaemon(true);
        t.start();
    }

    // ------------------------------------------------------------------ données et instance

    private static Path dossierDonnees() {
        String force = System.getProperty("app.donnees");
        if (force != null && !force.isBlank()) return Paths.get(force).toAbsolutePath();
        String local = System.getenv("LOCALAPPDATA");
        Path base = local != null && !local.isBlank() ? Paths.get(local) : Paths.get(System.getProperty("user.home"), ".local");
        return base.resolve("EcoleNumerique");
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

    /** Adresse de l'instance déjà lancée (attend jusqu'à 90 s qu'elle ait fini de démarrer). */
    private static String attendreAdresseExistante() throws InterruptedException {
        Path fichier = donnees.resolve("adresse.txt");
        for (int i = 0; i < 180; i++) {
            try {
                if (Files.isRegularFile(fichier)) {
                    String url = Files.readString(fichier, StandardCharsets.UTF_8).trim();
                    if (url.startsWith("http://127.0.0.1:")) return url;
                }
            } catch (IOException ignored) {
            }
            Thread.sleep(500);
        }
        return null;
    }

    private static int portLibre() throws IOException {
        InetAddress local = InetAddress.getLoopbackAddress();
        try (ServerSocket s = new ServerSocket(PORT_PREFERE, 0, local)) {
            return s.getLocalPort();
        } catch (IOException occupe) {
            try (ServerSocket s = new ServerSocket(0, 0, local)) {
                return s.getLocalPort();
            }
        }
    }

    /** Clé de signature des sessions, propre à ce poste, créée au premier lancement. */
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

    // ------------------------------------------------------------------ fenêtre

    /**
     * Ouvre l'application dans une fenêtre Edge sans barre d'adresse, avec un profil dédié.
     * Pour la première fenêtre, l'application s'arrête quand toutes ses fenêtres sont fermées.
     */
    private static void ouvrirFenetre(String url, boolean suivre) {
        Path edge = trouverEdge();
        if (edge == null) {
            try {
                Desktop.getDesktop().browse(URI.create(url));
            } catch (Exception e) {
                message("Ouvrez cette adresse dans votre navigateur : " + url, false);
            }
            return;
        }
        try {
            Process p = new ProcessBuilder(edge.toString(), "--app=" + url,
                    "--user-data-dir=" + donnees.resolve("fenetre"),
                    "--no-first-run", "--no-default-browser-check", "--disable-sync")
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if (suivre) {
                long debut = System.currentTimeMillis();
                Thread t = new Thread(() -> {
                    try {
                        p.waitFor();
                    } catch (InterruptedException e) {
                        return;
                    }
                    // Un Edge qui rend la main aussitôt a confié la fenêtre à un Edge déjà ouvert : on ne quitte pas
                    if (System.currentTimeMillis() - debut > 8000) quitter();
                }, "suivi-fenetre");
                t.setDaemon(true);
                t.start();
            }
        } catch (IOException e) {
            message("Impossible d'ouvrir la fenêtre. Ouvrez cette adresse dans votre navigateur : " + url, false);
        }
    }

    private static Path trouverEdge() {
        for (String variable : List.of("ProgramFiles(x86)", "ProgramFiles", "LOCALAPPDATA")) {
            String base = System.getenv(variable);
            if (base == null) continue;
            Path p = Paths.get(base, "Microsoft", "Edge", "Application", "msedge.exe");
            if (Files.isRegularFile(p)) return p;
        }
        return null;
    }

    // ------------------------------------------------------------------ icône et écran de démarrage

    private static void iconeNotification() {
        if (!SystemTray.isSupported()) return;
        PopupMenu menu = new PopupMenu();
        MenuItem ouvrir = new MenuItem("Ouvrir " + NOM);
        ouvrir.addActionListener(e -> ouvrirFenetre(adresse, false));
        MenuItem dossier = new MenuItem("Ouvrir le dossier des données");
        dossier.addActionListener(e -> {
            try {
                Desktop.getDesktop().open(donnees.toFile());
            } catch (Exception ignored) {
            }
        });
        MenuItem fermer = new MenuItem("Quitter");
        fermer.addActionListener(e -> quitter());
        menu.add(ouvrir);
        menu.add(dossier);
        menu.addSeparator();
        menu.add(fermer);

        TrayIcon icone = new TrayIcon(Icone.image(32), NOM, menu);
        icone.setImageAutoSize(true);
        icone.addActionListener(e -> ouvrirFenetre(adresse, false));
        try {
            SystemTray.getSystemTray().add(icone);
        } catch (AWTException ignored) {
        }
    }

    private static JWindow ecranDemarrage() {
        JWindow w = new JWindow();
        JPanel p = new JPanel(new BorderLayout(14, 0));
        p.setBackground(new Color(0x4F46E5));
        p.setBorder(BorderFactory.createEmptyBorder(22, 26, 22, 30));
        p.add(new JLabel(new ImageIcon(Icone.image(56))), BorderLayout.WEST);
        JLabel texte = new JLabel("<html><div style='color:white'><b style='font-size:15px'>" + NOM
                + "</b><br/><span style='font-size:11px'>Démarrage en cours…</span></div></html>");
        p.add(texte, BorderLayout.CENTER);
        w.setContentPane(p);
        w.pack();
        w.setLocationRelativeTo(null);
        w.setAlwaysOnTop(true);
        w.setVisible(true);
        return w;
    }

    // ------------------------------------------------------------------ arrêt et messages

    private static synchronized void quitter() {
        try {
            if (contexte != null) SpringApplication.exit(contexte);
        } finally {
            try {
                Files.deleteIfExists(donnees.resolve("adresse.txt"));
                if (verrou != null) verrou.release();
            } catch (IOException ignored) {
            }
            System.exit(0);
        }
    }

    private static void message(String texte, boolean erreur) {
        JOptionPane.showMessageDialog(null, texte, NOM,
                erreur ? JOptionPane.ERROR_MESSAGE : JOptionPane.INFORMATION_MESSAGE);
    }

    private static String causeRacine(Throwable t) {
        Throwable c = t;
        while (c.getCause() != null && c.getCause() != c) c = c.getCause();
        String m = c.getMessage();
        return m == null || m.isBlank() ? c.getClass().getSimpleName() : m;
    }
}
