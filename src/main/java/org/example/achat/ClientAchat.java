package org.example.achat;

import org.example.config.Configuration;
import java.io.IOException;

public class ClientAchat {
    public static void main(String[] args) {
        try {
            Configuration config = Configuration.charger(args, "client-achat.properties");
            String hote = config.obligatoire("IP_SERVEUR").strip();
            int port = config.port("PORT_PAYMENT");
            System.out.printf("Client Achat : configuration valide (serveur %s, port %d).%n", hote, port);
        } catch (IOException | IllegalArgumentException e) {
            System.err.printf("%s%n", e.getMessage());
            System.exit(1);
        }
    }
}
