package org.example;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class ClientObep {
    private final int delaiConnexion;
    private final int delaiReponse;

    private Socket socket;
    private DataInputStream entree;
    private DataOutputStream sortie;

    ClientObep(int delaiConnexion, int delaiReponse) {
        this.delaiConnexion = delaiConnexion;
        this.delaiReponse = delaiReponse;
    }

    record Choix(int id, String libelle) {
        @Override
        public String toString() {
            return libelle;
        }
    }

    record Listes(List<Choix> auteurs, List<Choix> sujets, List<String> avertissements) {}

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

    Listes ouvrirSession(String hote, int port, String login, String motDePasse)
            throws IOException, Refus {
        socket = new Socket();
        try {
            try {
                socket.connect(new InetSocketAddress(hote, port), delaiConnexion);
            } catch (IOException e) {
                throw new IOException("Impossible de joindre le serveur " + hote + ":" + port + ".", e);
            }

            socket.setSoTimeout(delaiReponse);
            entree = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            sortie = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
            verifierOk(echanger("LOGIN", login, motDePasse));
            List<String> avertissements = new ArrayList<>();
            List<Choix> auteurs = lireListe("GET_AUTHORS", 3, avertissements);
            List<Choix> sujets = lireListe("GET_SUBJECTS", 2, avertissements);
            return new Listes(auteurs, sujets, avertissements);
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

    private List<Choix> lireListe(String commande, int champsParLigne, List<String> avertissements)
            throws IOException, Refus {
        String[] champs;
        try {
            champs = echanger(commande);
        } catch (Refus e) {
            if (!estOuvert()) {
                throw e;
            }
            // Comme dans Qt, le refus d'une liste n'empêche pas de charger l'autre.
            avertissements.add(commande + " : " + e.getMessage());
            return List.of();
        }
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
        trace(commande, nombre + " résultat(s)");
        return liste;
    }

    private int ajouter(String commande, String... valeurs) throws IOException, Refus {
        try {
            String[] champs = echanger(commande, valeurs);
            if (champs.length != 2) {
                throw reponseInvalide();
            }
            if (champs[1].equals("-1")) {
                trace(commande, "refus (-1)");
                throw new Refus("Ajout refusé par le serveur. Vérifiez les données et les doublons.");
            }
            int id = lireId(champs[1]);
            trace(commande, "id=" + id);
            return id;
        } catch (IOException e) {
            fermer();
            throw new AjoutIncertain(e);
        }
    }

    private static void verifierOk(String[] champs) throws IOException {
        if (champs.length != 2 || !champs[1].equals("ok")) {
            throw reponseInvalide();
        }
        trace(champs[0], "ok");
    }

    private static void trace(String commande, String resultat) {
        System.out.printf("[OBEP] [%s] %s : %s%n", Thread.currentThread().getName(), commande, resultat);
    }

    private String[] echanger(String commande, String... valeurs) throws IOException, Refus {
        TrameObep.envoyer(sortie, commande, valeurs);
        String[] champs = TrameObep.recevoir(entree);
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
            trace(commande, "refus (ko)");
            throw new Refus(champs[2]);
        }
        if (!champs[0].equals(commande)) {
            throw reponseInvalide();
        }
        return champs;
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
