package org.example.achat;

import org.example.config.Configuration;
import org.example.model.dao.ConnectDB;

import java.io.IOException;
import java.sql.SQLException;

public class ServeurAchat {
    public static void main(String[] args) {
        try {
            Configuration config = Configuration.charger(args, "serveur-achat.properties");
            int port = config.port("PORT_PAYMENT");
            int taillePool = config.entierPositif("NB_THREADS_POOL");
            String url = config.obligatoire("JDBC_URL").strip();
            String utilisateur = config.obligatoire("JDBC_USER").strip();
            String motDePasse = config.obligatoire("JDBC_PASSWORD");
            try (ConnectDB db = new ConnectDB(url, utilisateur, motDePasse)) {
                System.out.printf("Serveur Achat : JDBC connecté, port configuré %d, pool de %d threads.%n",
                        port, taillePool);
            }
        } catch (IOException | IllegalArgumentException e) {
            System.err.printf("%s%n", e.getMessage());
            System.exit(1);
        } catch (SQLException e) {
            System.err.printf("Serveur Achat : erreur JDBC (état SQL %s, code %d).%n",
                    e.getSQLState(), e.getErrorCode());
            System.exit(1);
        }
    }
}
