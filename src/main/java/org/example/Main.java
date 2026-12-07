package org.example;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import java.io.IOException;
import java.io.Reader;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Properties;

public class Main {
    private static final String NOM_CONFIGURATION = "ServeurEncodage.conf";

    public static void main(String[] args) {
        Properties configuration = new Properties();
        String erreur = chargerConfiguration(args, configuration);

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (ReflectiveOperationException | UnsupportedLookAndFeelException e) {
                // Swing conserve son apparence par défaut.
            }

            FenetreEncodage fenetre = new FenetreEncodage(
                    configuration.getProperty("IP_SERVEUR", ""), configuration.getProperty("PORT_ENCODING", ""));
            new ControleurEncodage(fenetre, new ClientObep());
            fenetre.setVisible(true);
            if (erreur != null) {
                fenetre.afficherErreur(erreur);
            }
        });
    }

    private static String chargerConfiguration(String[] args, Properties configuration) {
        try {
            Path chemin = args.length > 0 ? Path.of(args[0]) : cheminParDefaut();
            try (Reader lecteur = Files.newBufferedReader(chemin)) {
                configuration.load(lecteur);
            }
            return null;
        } catch (NoSuchFileException e) {
            if (args.length == 0) {
                return null;
            }
            return "Fichier de configuration introuvable (" + e.getFile() + ").";
        } catch (IOException | URISyntaxException | IllegalArgumentException e) {
            configuration.clear();
            return "Impossible de lire la configuration du serveur. Saisissez l’adresse et le port dans Login.";
        }
    }

    private static Path cheminParDefaut() throws URISyntaxException {
        Path application = Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        if (Files.isRegularFile(application)) {
            return application.resolveSibling(NOM_CONFIGURATION);
        }
        return Path.of(NOM_CONFIGURATION);
    }
}
