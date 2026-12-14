package com.gestionnaire.gestion;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.net.*;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.List;

/**
 * Poste de l'école (version multi-postes) : ne garde aucune donnée, ouvre l'application du serveur.
 * Ordre de recherche du serveur : celui mémorisé, ce PC lui-même, une recherche sur le réseau local,
 * puis l'adresse saisie par l'utilisateur. Le serveur trouvé est mémorisé.
 * « --trouver-serveur » affiche seulement l'adresse trouvée (diagnostic, sans fenêtre).
 */
public final class Poste {

    private static final String NOM = Bureau.NOM;

    private Poste() {}

    public static boolean estDemande(String[] args) {
        List<String> a = List.of(args);
        return a.contains("--poste") || a.contains("--trouver-serveur");
    }

    /** Un serveur trouvé : adresse à ouvrir et nom de l'établissement. */
    record Trouve(String url, String nom) {}

    public static void lancer(String[] args) {
        boolean diagnostic = List.of(args).contains("--trouver-serveur");
        if (diagnostic) {
            Trouve t = chercher(false);
            System.out.println(t == null ? "AUCUN" : t.url() + " (" + t.nom() + ")");
            System.exit(t == null ? 2 : 0);
            return;
        }
        System.setProperty("java.awt.headless", "false");
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        JWindow ecran = ecranRecherche();
        Trouve trouve = chercher(true);
        ecran.dispose();
        if (trouve == null && serveurInstalleIci()) {
            // PC serveur : chercher ailleurs n'aurait pas de sens, c'est le serveur de ce PC qui ne démarre pas
            JOptionPane.showMessageDialog(devant(),
                    "Le serveur École Numérique installé sur ce PC ne répond pas.\n\n"
                            + "Redémarrez le PC, puis rouvrez École Numérique.\n"
                            + "Si le problème continue, relancez l'installation en choisissant « Serveur ».",
                    NOM, JOptionPane.ERROR_MESSAGE);
            System.exit(1);
            return;
        }
        while (trouve == null) {
            String saisie = (String) JOptionPane.showInputDialog(devant(),
                    "Le serveur de l'école est introuvable.\n\n"
                            + "Vérifiez que le PC serveur est allumé et relié au même réseau,\n"
                            + "puis saisissez son adresse (par exemple 192.168.1.10) :",
                    NOM, JOptionPane.WARNING_MESSAGE, null, null, adresseMemorisee().orElse(""));
            if (saisie == null || saisie.isBlank()) {
                System.exit(0);
                return;
            }
            String url = normaliser(saisie);
            if (url != null && repond(url)) trouve = new Trouve(url, "");
            else JOptionPane.showMessageDialog(devant(), "Aucun serveur École Numérique ne répond à cette adresse.",
                    NOM, JOptionPane.ERROR_MESSAGE);
        }
        memoriser(trouve.url());
        ouvrirFenetre(trouve.url());
        System.exit(0);
    }

    // ------------------------------------------------------------------ recherche

    static Trouve chercher(boolean avecMemoire) {
        // -Dapp.poste.reseauSeul=true : ne chercher que sur le réseau (essais de la recherche)
        boolean reseauSeul = Boolean.getBoolean("app.poste.reseauSeul");
        Optional<String> memo = reseauSeul ? Optional.empty() : adresseMemorisee();
        if (memo.isPresent() && repond(memo.get())) return new Trouve(memo.get(), "");
        String local = "http://127.0.0.1:" + port() + "/";
        if (!reseauSeul && repond(local)) return new Trouve(local, "");
        // Sur le PC serveur, le serveur peut être encore en train de démarrer (juste après l'installation ou l'allumage)
        if (avecMemoire && !reseauSeul && serveurInstalleIci()) {
            long fin = System.currentTimeMillis() + 90_000;
            while (System.currentTimeMillis() < fin) {
                try {
                    Thread.sleep(2000);
                } catch (InterruptedException e) {
                    break;
                }
                if (repond(local)) return new Trouve(local, "");
            }
        }
        List<Trouve> reseau = rechercherSurReseau(port() + 1, 1500);
        // le serveur peut aussi utiliser un autre port : la réponse donne le bon
        reseau.removeIf(t -> !repond(t.url()));
        if (reseau.isEmpty()) return null;
        if (reseau.size() == 1 || !avecMemoire) return reseau.get(0);
        Object choix = JOptionPane.showInputDialog(devant(), "Plusieurs serveurs ont été trouvés. Lequel utiliser ?", NOM,
                JOptionPane.QUESTION_MESSAGE, null,
                reseau.stream().map(t -> t.nom() + " — " + t.url()).toArray(), null);
        if (choix == null) return null;
        return reseau.stream().filter(t -> choix.equals(t.nom() + " — " + t.url())).findFirst().orElse(null);
    }

    /** Port du serveur cherché (18080, ou -Dapp.port pour les essais). */
    private static int port() {
        return Integer.getInteger("app.port", Serveur.PORT_DEFAUT);
    }

    /** Fenêtre invisible au premier plan : les boîtes de dialogue ne restent pas cachées derrière les autres fenêtres. */
    private static JFrame devant() {
        JFrame f = new JFrame(NOM);
        f.setUndecorated(true);
        f.setAlwaysOnTop(true);
        f.setSize(1, 1);
        f.setLocationRelativeTo(null);
        f.setVisible(true);
        return f;
    }

    /** Le lanceur du serveur est installé à côté de ce programme (PC serveur). */
    private static boolean serveurInstalleIci() {
        String exe = System.getProperty("jpackage.app-path");
        if (exe == null || exe.isBlank()) return false;
        Path dossier = Paths.get(exe).getParent();
        return dossier != null && Files.isRegularFile(dossier.resolve("EcoleNumeriqueServeur.exe"));
    }

    /** Envoie la question en diffusion sur chaque réseau du PC et recueille les réponses. */
    static List<Trouve> rechercherSurReseau(int portUdp, int attenteMs) {
        Map<String, Trouve> trouves = new LinkedHashMap<>();
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setBroadcast(true);
            socket.setSoTimeout(250);
            byte[] question = Serveur.QUESTION.getBytes(StandardCharsets.UTF_8);
            for (InetAddress diffusion : adressesDeDiffusion()) {
                try {
                    socket.send(new DatagramPacket(question, question.length, diffusion, portUdp));
                } catch (IOException ignored) {
                }
            }
            long fin = System.currentTimeMillis() + attenteMs;
            byte[] tampon = new byte[512];
            while (System.currentTimeMillis() < fin) {
                DatagramPacket p = new DatagramPacket(tampon, tampon.length);
                try {
                    socket.receive(p);
                } catch (SocketTimeoutException e) {
                    continue;
                }
                String[] morceaux = new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8).split(";", 3);
                if (morceaux.length < 2 || !Serveur.REPONSE.equals(morceaux[0]) || !morceaux[1].matches("\\d{2,5}")) continue;
                String hote = p.getAddress().getHostAddress();
                if (p.getAddress() instanceof Inet6Address) hote = "[" + hote + "]";
                String url = "http://" + hote + ":" + morceaux[1] + "/";
                trouves.putIfAbsent(url, new Trouve(url, morceaux.length > 2 ? morceaux[2] : ""));
            }
        } catch (IOException ignored) {
        }
        return new ArrayList<>(trouves.values());
    }

    private static Set<InetAddress> adressesDeDiffusion() {
        Set<InetAddress> resultat = new LinkedHashSet<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InterfaceAddress a : ni.getInterfaceAddresses()) {
                    if (a.getBroadcast() != null) resultat.add(a.getBroadcast());
                }
            }
        } catch (SocketException ignored) {
        }
        try {
            resultat.add(InetAddress.getByName("255.255.255.255"));
        } catch (UnknownHostException ignored) {
        }
        return resultat;
    }

    /** Le serveur répond-il, et est-ce bien École Numérique ? */
    static boolean repond(String url) {
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
            HttpResponse<String> r = client.send(HttpRequest.newBuilder(URI.create(url + "api/installation"))
                    .timeout(Duration.ofSeconds(3)).GET().build(), HttpResponse.BodyHandlers.ofString());
            return r.statusCode() == 200 && r.body().contains("aInstaller");
        } catch (Exception e) {
            return false;
        }
    }

    /** « 192.168.1.10 », « 192.168.1.10:18080 » ou « http://... » → « http://hote:port/ ». */
    static String normaliser(String saisie) {
        String s = saisie.trim();
        if (!s.matches("(?i)https?://.*")) s = "http://" + s;
        try {
            URI u = URI.create(s);
            if (u.getHost() == null) return null;
            int port = u.getPort() > 0 ? u.getPort() : port();
            return u.getScheme().toLowerCase(Locale.ROOT) + "://" + u.getHost() + ":" + port + "/";
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ mémoire et fenêtre

    private static Path dossierPoste() {
        String appdata = System.getenv("APPDATA");
        Path base = appdata != null && !appdata.isBlank() ? Paths.get(appdata) : Paths.get(System.getProperty("user.home"));
        return base.resolve("EcoleNumerique");
    }

    static Optional<String> adresseMemorisee() {
        try {
            Path f = dossierPoste().resolve("serveur.txt");
            if (Files.isRegularFile(f)) {
                String url = Files.readString(f, StandardCharsets.UTF_8).trim();
                if (url.matches("https?://.+")) return Optional.of(url.endsWith("/") ? url : url + "/");
            }
        } catch (IOException ignored) {
        }
        return Optional.empty();
    }

    private static void memoriser(String url) {
        try {
            Files.createDirectories(dossierPoste());
            Files.writeString(dossierPoste().resolve("serveur.txt"), url, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    private static void ouvrirFenetre(String url) {
        Path edge = trouverEdge();
        if (edge != null) {
            String local = System.getenv("LOCALAPPDATA");
            Path profil = (local != null ? Paths.get(local) : dossierPoste()).resolve("EcoleNumerique").resolve("fenetre-poste");
            try {
                new ProcessBuilder(edge.toString(), "--app=" + url, "--user-data-dir=" + profil,
                        "--no-first-run", "--no-default-browser-check", "--disable-sync")
                        .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
                return;
            } catch (IOException ignored) {
            }
        }
        try {
            Desktop.getDesktop().browse(URI.create(url));
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Ouvrez cette adresse dans votre navigateur : " + url, NOM,
                    JOptionPane.INFORMATION_MESSAGE);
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

    private static JWindow ecranRecherche() {
        JWindow w = new JWindow();
        JPanel p = new JPanel(new BorderLayout(14, 0));
        p.setBackground(new Color(0x4F46E5));
        p.setBorder(BorderFactory.createEmptyBorder(22, 26, 22, 30));
        p.add(new JLabel(new ImageIcon(Icone.image(56))), BorderLayout.WEST);
        p.add(new JLabel("<html><div style='color:white'><b style='font-size:15px'>" + NOM
                + "</b><br/><span style='font-size:11px'>Recherche du serveur de l'école…</span></div></html>"), BorderLayout.CENTER);
        w.setContentPane(p);
        w.pack();
        w.setLocationRelativeTo(null);
        w.setAlwaysOnTop(true);
        w.setVisible(true);
        return w;
    }
}
