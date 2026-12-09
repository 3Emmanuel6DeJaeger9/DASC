package org.example;

import org.example.config.Configuration;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import java.io.IOException;

public class Main {
    public static void main(String[] args) {
        try {
            Configuration config = Configuration.charger(args, "client-encodage.properties");
            String hote = config.obligatoire("IP_SERVEUR").strip();
            int port = config.port("PORT_ENCODING");
            ClientObep client = new ClientObep(config.entierPositif("DELAI_CONNEXION_MS"),
                    config.entierPositif("DELAI_REPONSE_MS"));
            System.out.printf("Client Encodage : serveur %s, port %d.%n", hote, port);
            SwingUtilities.invokeLater(() -> ouvrirFenetre(hote, port, client));
        } catch (IOException | IllegalArgumentException e) {
            System.err.printf("%s%n", e.getMessage());
            System.exit(1);
        }
    }

    private static void ouvrirFenetre(String hote, int port, ClientObep client) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (ReflectiveOperationException | UnsupportedLookAndFeelException e) {
            // Swing conserve son apparence par défaut.
        }
        FenetreEncodage fenetre = new FenetreEncodage(hote, Integer.toString(port));
        new ControleurEncodage(fenetre, client);
        fenetre.setVisible(true);
    }
}
