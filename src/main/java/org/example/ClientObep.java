package org.example;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class ClientObep {
    private static final int LONGUEUR_MAX = 9999;
    private static final int DELAI_CONNEXION = 5000;
    private static final int DELAI_REPONSE = 10000;
    private static final int DELAI_FILE_ATTENTE = 60000;

    private Socket socket;
    private DataInputStream entree;
    private DataOutputStream sortie;

    record Choix(int id, String libelle) {
        @Override
        public String toString() {
            return libelle;
        }
    }

    record Listes(List<Choix> auteurs, List<Choix> sujets) {}

    static final class Refus extends Exception {
        Refus(String message) {
            super(message);
        }
    }

    static final class AjoutIncertain extends IOException {
        AjoutIncertain(IOException cause) {
            super("Impossible de confirmer l’ajout. Vérifiez s’il a été enregistré avant de le saisir à nouveau.", cause);
        }
    }

    Listes ouvrirSession(String hote, int port, String login, String motDePasse, Runnable enAttente)
            throws IOException, Refus {
        socket = new Socket();
        try {
            try {
                socket.connect(new InetSocketAddress(hote, port), DELAI_CONNEXION);
            } catch (IOException e) {
                throw new IOException("Impossible de joindre le serveur " + hote + ":" + port + ".", e);
            }

            socket.setSoTimeout(DELAI_REPONSE);
            entree = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            sortie = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
            envoyer("CONNECT");
            String statut = recevoir();
            if (statut.equals("CONNECT#WAIT")) {
                enAttente.run();
                socket.setSoTimeout(DELAI_FILE_ATTENTE);
                try {
                    statut = recevoir();
                } catch (SocketTimeoutException e) {
                    throw new IOException("Le serveur est encore occupé. Réessayez dans un instant.", e);
                }
                socket.setSoTimeout(DELAI_REPONSE);
            }
            if (statut.equals("CONNECT#FULL")) {
                throw new Refus("La file d’attente du serveur est pleine. Réessayez dans un instant.");
            }
            if (!statut.equals("CONNECT#READY")) {
                throw reponseInvalide();
            }

            verifierOk(echanger("LOGIN", login, motDePasse));
            return new Listes(lireListe("GET_AUTHORS", 3), lireListe("GET_SUBJECTS", 2));
        } catch (IOException | Refus e) {
            fermer();
            throw e;
        }
    }

    void fermerSession() throws IOException, Refus {
        try {
            verifierOk(echanger("LOGOUT"));
        } finally {
            fermer();
        }
    }

    Choix ajouterAuteur(String nom, String prenom, String naissance) throws IOException, Refus {
        int id = ajouter("ADD_AUTHOR", nom, prenom, naissance);
        return new Choix(id, nom + " " + prenom);
    }

    Choix ajouterSujet(String nom) throws IOException, Refus {
        return new Choix(ajouter("ADD_SUBJECT", nom), nom);
    }

    int ajouterLivre(Choix auteur, Choix sujet, String titre, String isbn, int pages, int stock,
                     float prix, int annee) throws IOException, Refus {
        // Le client Qt envoie le prix de type float arrondi à six décimales.
        long millioniemes = Math.round((double) prix * 1_000_000);
        String prixObep = String.format(Locale.ROOT, "%d.%06d",
                millioniemes / 1_000_000, millioniemes % 1_000_000);
        return ajouter("ADD_BOOK", Integer.toString(auteur.id()), Integer.toString(sujet.id()),
                titre, isbn, Integer.toString(pages), Integer.toString(stock), prixObep,
                Integer.toString(annee));
    }

    boolean estOuvert() {
        return socket != null;
    }

    private void fermer() {
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignore) {
                // La connexion n'est plus réutilisée après sa fermeture.
            } finally {
                socket = null;
                entree = null;
                sortie = null;
            }
        }
    }

    private List<Choix> lireListe(String commande, int champsParLigne) throws IOException, Refus {
        String[] champs = echanger(commande);
        if (champs.length < 3 || !champs[1].equals("ok")) {
            throw reponseInvalide();
        }
        int nombre = lireEntier(champs[2]);
        int donnees = champs.length - 3;
        if (donnees % champsParLigne != 0 || donnees / champsParLigne != nombre) {
            throw reponseInvalide();
        }

        List<Choix> liste = new ArrayList<>(nombre);
        for (int i = 3; i < champs.length; i += champsParLigne) {
            int id = lireId(champs[i]);
            String nom = champs[i + 1];
            if (champsParLigne == 3) {
                nom += " " + champs[i + 2];
            }
            liste.add(new Choix(id, nom));
        }
        return liste;
    }

    private int ajouter(String commande, String... valeurs) throws IOException, Refus {
        try {
            String[] champs = echanger(commande, valeurs);
            if (champs.length != 2) {
                throw reponseInvalide();
            }
            if (champs[1].equals("-1")) {
                throw new Refus("Ajout refusé par le serveur. Vérifiez les données et les doublons.");
            }
            return lireId(champs[1]);
        } catch (IOException e) {
            fermer();
            throw new AjoutIncertain(e);
        }
    }

    private static void verifierOk(String[] champs) throws IOException {
        if (champs.length != 2 || !champs[1].equals("ok")) {
            throw reponseInvalide();
        }
    }

    private String[] echanger(String commande, String... valeurs) throws IOException, Refus {
        StringBuilder requete = new StringBuilder(commande);
        for (String valeur : valeurs) {
            requete.append('#').append(valeur.replace("%", "%25").replace("#", "%23")
                    .replace("\r", "%0D").replace("\n", "%0A"));
        }
        envoyer(requete.toString());
        String[] champs = recevoir().split("#", -1);
        for (int i = 0; i < champs.length; i++) {
            champs[i] = decoder(champs[i]);
        }
        if (champs.length < 2 || !(champs[0].equals(commande) || champs[0].equals("ERROR"))) {
            throw reponseInvalide();
        }
        if (champs[1].equals("ko")) {
            if (champs.length != 3 || champs[2].isEmpty()) {
                throw reponseInvalide();
            }
            if (champs[2].equals("Authentification requise")) {
                fermer();
            }
            throw new Refus(champs[2]);
        }
        if (!champs[0].equals(commande)) {
            throw reponseInvalide();
        }
        return champs;
    }

    private void envoyer(String message) throws IOException {
        byte[] octets = message.getBytes(StandardCharsets.UTF_8);
        if (octets.length == 0 || octets.length > LONGUEUR_MAX) {
            throw new IOException("La requête dépasse la taille autorisée par OBEP.");
        }
        // TCP1 attend quatre chiffres ASCII, puis les octets du message.
        sortie.writeBytes(String.format(Locale.ROOT, "%04d", octets.length));
        sortie.write(octets);
        sortie.flush();
    }

    private String recevoir() throws IOException {
        byte[] entete = new byte[4];
        entree.readFully(entete);
        int longueur = lireEntier(new String(entete, StandardCharsets.US_ASCII));
        if (longueur < 1 || longueur > LONGUEUR_MAX) {
            throw reponseInvalide();
        }
        byte[] octets = new byte[longueur];
        entree.readFully(octets);
        // Conserver les octets jusqu’au décodage des champs et de leurs échappements %XX.
        return new String(octets, StandardCharsets.ISO_8859_1);
    }

    private static String decoder(String champ) throws IOException {
        ByteArrayOutputStream octets = new ByteArrayOutputStream(champ.length());
        for (int i = 0; i < champ.length(); i++) {
            int octet = champ.charAt(i);
            if (octet == '%') {
                if (i + 2 >= champ.length()) {
                    throw reponseInvalide();
                }
                int haut = Character.digit(champ.charAt(++i), 16);
                int bas = Character.digit(champ.charAt(++i), 16);
                if (haut < 0 || bas < 0) {
                    throw reponseInvalide();
                }
                octet = haut * 16 + bas;
            }
            if (octet == 0) {
                throw reponseInvalide();
            }
            octets.write(octet);
        }
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(octets.toByteArray())).toString();
        } catch (CharacterCodingException e) {
            throw reponseInvalide();
        }
    }

    private static int lireEntier(String texte) throws IOException {
        if (texte.isEmpty() || !texte.chars().allMatch(c -> c >= '0' && c <= '9')) {
            throw reponseInvalide();
        }
        try {
            return Integer.parseInt(texte);
        } catch (NumberFormatException e) {
            throw reponseInvalide();
        }
    }

    private static int lireId(String texte) throws IOException {
        int id = lireEntier(texte);
        if (id == 0) {
            throw reponseInvalide();
        }
        return id;
    }

    private static IOException reponseInvalide() {
        return new IOException("Réponse OBEP invalide.");
    }
}
