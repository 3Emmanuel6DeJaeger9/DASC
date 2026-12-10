package echo;

import ServeurGeneriqueTCP.FinConnexionException;
import ServeurGeneriqueTCP.Logger;
import ServeurGeneriqueTCP.Protocole;
import ServeurGeneriqueTCP.Reponse;
import ServeurGeneriqueTCP.Requete;
import ServeurGeneriqueTCP.ServeurTCP;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Reader;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class VerificationEcho {
    private record Echo(String texte) implements Requete {}
    private record Retour(String texte) implements Reponse {}
    private record Fin() implements Requete {}

    private static final class ProtocoleEcho implements Protocole {
        @Override
        public String getNom() {
            return "Écho";
        }

        @Override
        public Reponse TraiteRequete(Requete requete, Socket socket) throws FinConnexionException {
            if (requete instanceof Fin) {
                throw new FinConnexionException(new Retour("Au revoir"));
            }
            return new Retour(((Echo) requete).texte());
        }
    }

    private static final class Client implements AutoCloseable {
        private final String nom;
        private final Socket socket = new Socket();
        private final ObjectOutputStream sortie;
        private final ObjectInputStream entree;

        Client(String nom, InetSocketAddress adresse, int delai) throws IOException {
            this.nom = nom;
            try {
                socket.connect(adresse, delai);
                socket.setSoTimeout(delai);
                sortie = new ObjectOutputStream(socket.getOutputStream());
                sortie.flush();
                entree = new ObjectInputStream(socket.getInputStream());
            } catch (IOException e) {
                socket.close();
                throw e;
            }
        }

        void envoyer(Requete requete) throws IOException {
            sortie.writeObject(requete);
            sortie.flush();
        }

        void verifier(String attendu) throws IOException, ClassNotFoundException {
            Object recu = entree.readObject();
            if (!new Retour(attendu).equals(recu)) {
                throw new AssertionError("Réponse incorrecte pour " + nom);
            }
            System.out.printf("[%s] port local %d, reçu %s%n", nom, socket.getLocalPort(), attendu);
        }

        void verifierFermeture() throws IOException, ClassNotFoundException {
            try {
                entree.readObject();
                throw new AssertionError("Fermeture attendue pour " + nom);
            } catch (EOFException e) {
                System.out.printf("[%s] fermeture confirmée%n", nom);
            }
        }

        @Override
        public void close() throws IOException {
            socket.close();
        }
    }

    // Le programme de démonstration doit compiler avec le seul JAR générique.
    private static int entier(Properties config, Path fichier, String cle, int minimum, int maximum) {
        try {
            int valeur = Integer.parseInt(config.getProperty(cle, "").strip());
            if (valeur >= minimum && valeur <= maximum) {
                return valeur;
            }
        } catch (NumberFormatException e) {
            // Le diagnostic ci-dessous précise la clé et les limites.
        }
        throw new IllegalArgumentException(fichier + " [" + cle + "] entier attendu de " + minimum + " à " + maximum);
    }

    public static void main(String[] args) throws Exception {
        Path fichier = Path.of(args.length == 0 ? "config/echo.properties" : args[0]);
        Properties config = new Properties();
        try (Reader lecteur = Files.newBufferedReader(fichier)) {
            config.load(lecteur);
        }
        String adresseServeur = config.getProperty("IP_SERVEUR", "").strip();
        if (adresseServeur.isEmpty()) {
            throw new IllegalArgumentException(fichier + " [IP_SERVEUR] adresse obligatoire.");
        }
        InetAddress hote = InetAddress.getByName(adresseServeur);
        int port = entier(config, fichier, "PORT_ECHO", 0, 65535);
        int taille = entier(config, fichier, "NB_THREADS_POOL", 1, Integer.MAX_VALUE);
        int delai = entier(config, fichier, "DELAI_TEST_MS", 1, Integer.MAX_VALUE);
        Logger console = message -> System.out.printf("%s%n", message);
        try (ServeurTCP serveur = new ServeurTCP(hote, port, taille, new ProtocoleEcho(), console)) {
            InetSocketAddress adresse = new InetSocketAddress(hote, serveur.getPort());
            try (Client a = new Client("A", adresse, delai)) {
                a.envoyer(new Echo("A1"));
                a.verifier("A1");
                System.out.println("[A] connexion ouverte et inactive");
                try (Client b = new Client("B", adresse, delai)) {
                    b.envoyer(new Echo("B1"));
                    b.verifier("B1");
                    a.envoyer(new Echo("A2"));
                    a.verifier("A2");
                    System.out.printf("Scénario A1 / B1 / A2 réussi avec %d thread(s) de traitement.%n", taille);

                    b.envoyer(new Echo("B2"));
                    b.envoyer(new Echo("B3"));
                    b.verifier("B2");
                    b.verifier("B3");
                    b.envoyer(new Fin());
                    b.verifier("Au revoir");
                    b.verifierFermeture();
                }
            }
        }
    }
}
