package org.example.achat;

import org.example.config.Configuration;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;

public class ClientAchat {
    public static void main(String[] args) {
        try {
            Configuration config = Configuration.charger(args, "client-achat.properties");
            String hote = config.obligatoire("IP_SERVEUR").strip();
            int port = config.port("PORT_PAYMENT");
            int connexion = config.entierPositif("DELAI_CONNEXION_MS");
            int reponse = config.entierPositif("DELAI_REPONSE_MS");
            System.out.printf("Client Achat : serveur %s, port %d.%n", hote, port);
            SwingUtilities.invokeLater(() -> ouvrir(hote, port, connexion, reponse));
        } catch (IOException | IllegalArgumentException e) {
            System.err.printf("%s%n", e.getMessage());
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null, e.getMessage(),
                    "Configuration du client Achat", JOptionPane.ERROR_MESSAGE));
        }
    }

    private static void ouvrir(String hote, int port, int connexion, int reponse) {
        JFrame fenetre = new JFrame("Librairie  |  Vente en magasin");
        VueAchat vue = new VueAchat();
        ControleurAchat controleur = new ControleurAchat(vue, hote, port, connexion, reponse);
        fenetre.setContentPane(vue);
        fenetre.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        fenetre.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (controleur.peutFermer()) {
                    fenetre.dispose();
                }
            }
        });
        fenetre.pack();
        Rectangle ecran = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        fenetre.setSize(Math.min(1120, ecran.width), Math.min(780, ecran.height));
        fenetre.setLocationRelativeTo(null);
        fenetre.setVisible(true);
        vue.nom.requestFocusInWindow();
    }
}
