package org.example;

import javax.swing.JSpinner;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.EOFException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

final class ControleurEncodage {
    private static final String NON_CONNECTE = "Non connecté";
    private static final String CONNECTE = "Connecté au serveur d’encodage";

    private final FenetreEncodage fenetre;
    private final ClientObep client;
    private boolean occupe;
    private boolean fermetureDemandee;
    private Session derniereSession;

    private record Session(String hote, int port, String login) {}

    ControleurEncodage(FenetreEncodage fenetre, ClientObep client) {
        this.fenetre = fenetre;
        this.client = client;

        fenetre.login.addActionListener(e -> ouvrirSession());
        fenetre.logout.addActionListener(e -> fermerSession());
        fenetre.quitter.addActionListener(e -> quitter());
        fenetre.ajouterAuteur.addActionListener(e -> ajouterAuteur());
        fenetre.ajouterSujet.addActionListener(e -> ajouterSujet());
        fenetre.ajouterLivre.addActionListener(e -> ajouterLivre());
        fenetre.vider.addActionListener(e -> fenetre.viderFormulaire());
        fenetre.auteurs.addActionListener(e -> actualiserBoutonLivre());
        fenetre.sujets.addActionListener(e -> actualiserBoutonLivre());
        fenetre.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                quitter();
            }
        });
        actualiserCommandes();
    }

    private void ouvrirSession() {
        FenetreEncodage.Identifiants identifiants = fenetre.demanderIdentifiants();
        if (identifiants == null) {
            return;
        }

        int port;
        try {
            port = Integer.parseInt(identifiants.port());
            if (identifiants.hote().isBlank() || port < 1 || port > 65535) {
                throw new NumberFormatException();
            }
            if (identifiants.login().isBlank()) {
                throw new IllegalArgumentException("Le login doit être renseigné.");
            }
            verifierTexte(identifiants.login(), "Le login", 255);
            verifierTexte(identifiants.motDePasse(), "Le mot de passe", 255);
        } catch (NumberFormatException e) {
            fenetre.afficherErreur("Indiquez l’adresse du serveur et un port de 1 à 65535.");
            return;
        } catch (IllegalArgumentException e) {
            fenetre.afficherErreur(e.getMessage());
            return;
        }

        Session session = new Session(identifiants.hote(), port, identifiants.login());
        executer("Connexion au serveur…", () -> client.ouvrirSession(session.hote(), session.port(),
                identifiants.login(), identifiants.motDePasse(), () -> SwingUtilities.invokeLater(() -> {
                    if (occupe && fenetre.isDisplayable()) {
                        fenetre.afficherStatut("Serveur occupé. En attente d’une place…");
                    }
                })), listes -> {
            fenetre.reinitialiserSession();
            listes.auteurs().forEach(fenetre.auteurs::addItem);
            listes.sujets().forEach(fenetre.sujets::addItem);
            if (session.equals(derniereSession)) {
                // Après une coupure, confirmer le classement du brouillon avant un nouvel ajout.
                fenetre.auteurs.setSelectedIndex(-1);
                fenetre.sujets.setSelectedIndex(-1);
            } else {
                fenetre.viderFormulaire();
            }
            derniereSession = session;
            fenetre.afficherStatut(CONNECTE);
        });
    }

    private void fermerSession() {
        derniereSession = null;
        fenetre.viderFormulaire();
        executer("Déconnexion…", () -> {
            client.fermerSession();
            return null;
        }, resultat -> {
            fenetre.reinitialiserSession();
            fenetre.afficherStatut(NON_CONNECTE);
        });
    }

    private void ajouterAuteur() {
        FenetreEncodage.NouvelAuteur auteur = fenetre.demanderAuteur();
        if (auteur == null) {
            return;
        }
        try {
            verifierNom(auteur.nom(), "Le nom");
            verifierNom(auteur.prenom(), "Le prénom");
            if (auteur.naissance().length() != 10 || LocalDate.parse(auteur.naissance()).getYear() < 1000) {
                throw new DateTimeException("Date hors format");
            }
        } catch (DateTimeException e) {
            fenetre.afficherErreur("Indiquez une date de naissance valide au format AAAA-MM-JJ.");
            return;
        } catch (IllegalArgumentException e) {
            fenetre.afficherErreur(e.getMessage());
            return;
        }

        executer("Ajout de l’auteur…",
                () -> client.ajouterAuteur(auteur.nom(), auteur.prenom(), auteur.naissance()), choix -> {
            fenetre.auteurs.addItem(choix);
            fenetre.auteurs.setSelectedItem(choix);
            fenetre.afficherStatut("Auteur ajouté.");
        });
    }

    private void ajouterSujet() {
        String saisie = fenetre.demanderSujet();
        if (saisie == null) {
            return;
        }
        String nom = saisie.strip();
        try {
            verifierNom(nom, "Le sujet");
        } catch (IllegalArgumentException e) {
            fenetre.afficherErreur(e.getMessage());
            return;
        }

        executer("Ajout du sujet…", () -> client.ajouterSujet(nom), choix -> {
            fenetre.sujets.addItem(choix);
            fenetre.sujets.setSelectedItem(choix);
            fenetre.afficherStatut("Sujet ajouté.");
        });
    }

    private void ajouterLivre() {
        ClientObep.Choix auteur = (ClientObep.Choix) fenetre.auteurs.getSelectedItem();
        ClientObep.Choix sujet = (ClientObep.Choix) fenetre.sujets.getSelectedItem();
        String titre = fenetre.titre.getText().strip();
        String isbn = fenetre.isbn.getText().strip();
        String prixSaisi = fenetre.prix.getText().strip().replace(',', '.');
        int pages;
        int annee;
        int stock;
        try {
            verifierTexte(titre, "Le titre", 100);
            verifierTexte(isbn, "L’ISBN", 20);
            pages = lireNombre(fenetre.pages, "le nombre de pages");
            annee = lireNombre(fenetre.annee, "l’année de publication");
            stock = lireNombre(fenetre.stock, "le stock");
            if (pages == 0) {
                throw new IllegalArgumentException("Indiquez au moins une page.");
            }
            if (!prixSaisi.matches("[0-9]{1,3}(\\.[0-9]{1,2})?")) {
                throw new IllegalArgumentException("Indiquez un prix de 0 à 999,99 avec deux décimales au maximum.");
            }
        } catch (IllegalArgumentException e) {
            fenetre.afficherErreur(e.getMessage());
            return;
        }

        float prix = Float.parseFloat(prixSaisi);
        executer("Ajout du livre…", () -> client.ajouterLivre(auteur, sujet, titre, isbn, pages, stock,
                prix, annee), id -> {
            fenetre.ajouterLigne(id, titre, auteur, sujet, isbn, pages, annee,
                    String.format(Locale.FRANCE, "%.2f", prix), stock);
            fenetre.afficherStatut("Livre ajouté (ID " + id + ").");
        });
    }

    private static int lireNombre(JSpinner champ, String libelle) {
        try {
            champ.commitEdit();
            return (int) champ.getValue();
        } catch (ParseException e) {
            throw new IllegalArgumentException("Vérifiez " + libelle + ".");
        }
    }

    private static void verifierNom(String nom, String libelle) {
        verifierTexte(nom, libelle, 20);
        if (nom.codePoints().anyMatch(Character::isDigit)) {
            throw new IllegalArgumentException(libelle + " doit être saisi sans chiffre.");
        }
    }

    private static void verifierTexte(String texte, String libelle, int max) {
        if (texte.isEmpty() || texte.indexOf('\0') >= 0) {
            throw new IllegalArgumentException(libelle + " doit être renseigné.");
        }
        if (texte.getBytes(StandardCharsets.UTF_8).length > max) {
            throw new IllegalArgumentException(libelle + " est trop long (maximum " + max + " octets en UTF-8).");
        }
    }

    private <T> void executer(String statut, Callable<T> action, Consumer<T> succes) {
        occupe = true;
        actualiserCommandes();
        fenetre.afficherStatut(statut);

        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return action.call();
            }

            @Override
            protected void done() {
                occupe = false;
                if (fermetureDemandee) {
                    fenetre.dispose();
                    return;
                }

                try {
                    succes.accept(get());
                    actualiserCommandes();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    afficherEchec(e);
                } catch (ExecutionException e) {
                    afficherEchec(e.getCause());
                }
            }
        }.execute();
    }

    private void afficherEchec(Throwable cause) {
        boolean connecte = client.estOuvert();
        if (!connecte) {
            fenetre.reinitialiserSession();
        }
        actualiserCommandes();
        fenetre.afficherStatut(connecte ? CONNECTE : NON_CONNECTE);

        String message = switch (cause) {
            case SocketTimeoutException e -> "Le serveur a mis trop de temps à répondre.";
            case EOFException e -> "La connexion au serveur a été interrompue.";
            case SocketException e -> "La connexion au serveur a été interrompue.";
            default -> cause.getMessage();
        };
        fenetre.afficherErreur(message == null ? "L’opération a échoué." : message);
    }

    private void actualiserCommandes() {
        fenetre.afficherEtat(!occupe && client.estOuvert(), occupe);
        actualiserBoutonLivre();
    }

    private void actualiserBoutonLivre() {
        fenetre.ajouterLivre.setEnabled(!occupe && client.estOuvert()
                && fenetre.auteurs.getSelectedItem() != null && fenetre.sujets.getSelectedItem() != null);
    }

    private void quitter() {
        if (occupe) {
            // La fermeture du processus libère aussi la socket pendant une attente réseau.
            System.exit(0);
        } else if (client.estOuvert()) {
            fermetureDemandee = true;
            fermerSession();
        } else {
            fenetre.dispose();
        }
    }
}
