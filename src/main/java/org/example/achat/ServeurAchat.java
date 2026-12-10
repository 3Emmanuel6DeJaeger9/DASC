package org.example.achat;

import ServeurGeneriqueTCP.Logger;
import ServeurGeneriqueTCP.ServeurTCP;
import org.example.config.Configuration;
import org.example.model.dao.ConnectDB;

import java.io.IOException;
import java.net.InetAddress;
import java.sql.SQLException;

public class ServeurAchat {
    public static void main(String[] args) {
        try {
            Configuration config = Configuration.charger(args, "serveur-achat.properties");
            int port = config.port("PORT_PAYMENT");
            int taillePool = config.entierPositif("NB_THREADS_POOL");
            InetAddress adresse = InetAddress.getByName(config.obligatoire("IP_ECOUTE").strip());
            String url = config.obligatoire("JDBC_URL").strip();
            String utilisateur = config.obligatoire("JDBC_USER").strip();
            String motDePasse = config.obligatoire("JDBC_PASSWORD");
            Logger console = message -> System.out.printf("%s%n", message);
            try (ConnectDB db = new ConnectDB(url, utilisateur, motDePasse);
                 ServeurTCP serveur = demarrer(adresse, port, taillePool, db, console)) {
                attendreFermeture(serveur);
            }
        } catch (IOException | IllegalArgumentException e) {
            System.err.printf("%s%n", e.getMessage());
            System.exit(1);
        } catch (SQLException e) {
            System.err.printf("Serveur Achat : erreur JDBC (état SQL %s, code %d).%n",
                    e.getSQLState(), e.getErrorCode());
            System.exit(1);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    static ServeurTCP demarrer(InetAddress adresse, int port, int taillePool, ConnectDB db,
                               Logger logger) throws IOException {
        return new ServeurTCP(adresse, port, taillePool, new ProtocoleBspp(db, logger), logger);
    }

    private static void attendreFermeture(ServeurTCP serveur) throws InterruptedException {
        // Ctrl+C réveille le main et attend la fermeture du serveur puis de JDBC.
        Thread principal = Thread.currentThread();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            principal.interrupt();
            try {
                principal.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "Arret-Achat"));
        serveur.attendreArret();
    }
}
