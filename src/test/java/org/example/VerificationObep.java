package org.example;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class VerificationObep {
    // Trames de référence produites par OBEPClient.c et Send de TCP1.c (V1).
    private static final String LOGIN = "0032LOGIN#élève%23%25#fictif%25%23";
    private static final String AUTEURS = "0011GET_AUTHORS";
    private static final String SUJETS = "0012GET_SUBJECTS";
    private static final String AUTEUR = "0039ADD_AUTHOR#Du%23pré#Éva%25#1980-02-29";
    private static final String SUJET = "0025ADD_SUBJECT#Poésie%23%25";
    private static final String LIVRE = "0069ADD_BOOK#31#41#Été %2350%25%0D%0ASuite#978-123#301#8#19.990000#2026";
    private static final String LOGOUT = "0006LOGOUT";

    public static void main(String[] args) throws Exception {
        try (ServerSocket serveur = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
             var thread = Executors.newSingleThreadExecutor()) {
            serveur.setSoTimeout(5000);
            Future<Void> scenario = thread.submit(() -> {
                simulerServeur(serveur);
                return null;
            });
            try {
                verifierClient(serveur.getInetAddress().getHostAddress(), serveur.getLocalPort());
            } finally {
                scenario.get();
            }
        }
        System.out.println("OBEP V1 : sept commandes et gestion des refus vérifiées.");
    }

    private static void verifierClient(String hote, int port) throws Exception {
        ClientObep client = new ClientObep(3000, 5000);
        try {
            client.ouvrirSession(hote, port, "élève#%", "fictif%#");
            throw new AssertionError("Login refusé accepté");
        } catch (ClientObep.Refus e) {
            verifier(!client.estOuvert() && e.getMessage().equals("Authentification impossible"));
        }

        var listes = client.ouvrirSession(hote, port, "élève#%", "fictif%#");
        verifier(listes.auteurs().getFirst().equals(new ClientObep.Choix(7, "René#% Éva")));
        verifier(listes.sujets().getFirst().equals(new ClientObep.Choix(9, "Art#%")));
        verifier(listes.avertissements().isEmpty());
        var auteur = client.ajouterAuteur("Du#pré", "Éva%", "1980-02-29");
        var sujet = client.ajouterSujet("Poésie#%");
        verifier(auteur.id() == 31 && sujet.id() == 41);
        try {
            client.ajouterSujet("Poésie#%");
            throw new AssertionError("Doublon accepté");
        } catch (ClientObep.Refus e) {
            verifier(client.estOuvert());
        }
        int id = client.ajouterLivre(auteur, sujet, "Été #50%\r\nSuite", "978-123", 301, 8, 19.99f, 2026);
        verifier(id == 51);
        client.fermerSession();
        verifier(!client.estOuvert());

        var partiel = client.ouvrirSession(hote, port, "élève#%", "fictif%#");
        verifier(partiel.auteurs().isEmpty() && partiel.sujets().size() == 1);
        verifier(partiel.avertissements().size() == 1 && client.estOuvert());
        client.fermerSession();
    }

    private static void simulerServeur(ServerSocket serveur) throws IOException {
        try (Socket socket = serveur.accept()) {
            echange(socket, LOGIN, "LOGIN#ko#Authentification impossible");
        }
        try (Socket socket = serveur.accept()) {
            echange(socket, LOGIN, "LOGIN#ok");
            echange(socket, AUTEURS, "GET_AUTHORS#ok#1#7#René%23%25#Éva");
            echange(socket, SUJETS, "GET_SUBJECTS#ok#1#9#Art%23%25");
            echange(socket, AUTEUR, "ADD_AUTHOR#31");
            echange(socket, SUJET, "ADD_SUBJECT#41");
            echange(socket, SUJET, "ADD_SUBJECT#-1");
            echange(socket, LIVRE, "ADD_BOOK#51");
            echange(socket, LOGOUT, "LOGOUT#ok");
        }
        try (Socket socket = serveur.accept()) {
            echange(socket, LOGIN, "LOGIN#ok");
            echange(socket, AUTEURS, "GET_AUTHORS#ko#Lecture impossible ou liste trop longue");
            echange(socket, SUJETS, "GET_SUBJECTS#ok#1#9#Art");
            echange(socket, LOGOUT, "LOGOUT#ok");
        }
    }

    private static void echange(Socket socket, String trame, String reponse) throws IOException {
        socket.setSoTimeout(5000);
        byte[] attendue = trame.getBytes(StandardCharsets.UTF_8);
        byte[] recue = new byte[attendue.length];
        new DataInputStream(socket.getInputStream()).readFully(recue);
        if (!Arrays.equals(recue, attendue)) {
            throw new AssertionError("Trame différente pour " + trame.substring(4).split("#")[0]);
        }
        byte[] corps = reponse.getBytes(StandardCharsets.UTF_8);
        byte[] entete = String.format(Locale.ROOT, "%04d", corps.length).getBytes(StandardCharsets.US_ASCII);
        OutputStream sortie = socket.getOutputStream();
        sortie.write(entete, 0, 2);
        sortie.write(entete, 2, 2);
        sortie.write(corps);
        sortie.flush();
    }

    private static void verifier(boolean condition) {
        if (!condition) {
            throw new AssertionError("État du client OBEP incorrect");
        }
    }
}
