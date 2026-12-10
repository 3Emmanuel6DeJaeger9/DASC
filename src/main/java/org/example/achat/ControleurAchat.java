package org.example.achat;

import ServeurGeneriqueTCP.Reponse;
import ServeurGeneriqueTCP.Requete;
import org.example.bspp.BSPP.*;
import org.example.model.entity.Book;
import org.example.model.viewmodel.BookSearchVM;

import javax.swing.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

final class ControleurAchat {
    private final VueAchat vue;
    private final String hote;
    private final int port, delaiConnexion, delaiReponse;
    private ConnexionBspp connexion;
    private Integer client;
    private PanierVente panier = new PanierVente();
    private List<Book> livres = List.of();
    private BookSearchVM criteres;
    private boolean occupe;

    ControleurAchat(VueAchat vue, String hote, int port, int delaiConnexion, int delaiReponse) {
        this.vue = vue;
        this.hote = hote;
        this.port = port;
        this.delaiConnexion = delaiConnexion;
        this.delaiReponse = delaiReponse;
        vue.accueillir.addActionListener(e -> identifier());
        vue.prenom.addActionListener(e -> vue.accueillir.doClick());
        vue.rechercher.addActionListener(e -> rechercher());
        vue.filtres.forEach(champ -> champ.addActionListener(e -> vue.rechercher.doClick()));
        vue.livres.getSelectionModel().addListSelectionListener(e -> boutons());
        vue.panier.getSelectionModel().addListSelectionListener(e -> boutons());
        vue.ajouter.addActionListener(e -> ajouter());
        vue.retirer.addActionListener(e -> retirer());
        vue.vider.addActionListener(e -> vider());
        vue.payer.addActionListener(e -> terminer(true));
        vue.annuler.addActionListener(e -> terminer(false));
    }

    private void boutons() {
        vue.activer(client != null, occupe);
    }

    private void identifier() {
        String nom = vue.nom.getText().strip();
        String prenom = vue.prenom.getText().strip();
        if (nom.isEmpty() || prenom.isEmpty()) {
            vue.informer("Indiquez le nom et le prénom du client.", true);
            return;
        }
        envoyer(new CLIENT(nom, prenom, vue.nouveau.isSelected()), reponse -> {
            if (reponse instanceof NumeroClient numero) {
                client = numero.clientId();
                vue.identite.setText("Client n° " + client);
                vue.nouveau.setSelected(false);
                rechercher();
            } else {
                vue.informer("Numéro de client attendu.", true);
            }
        });
    }

    private void rechercher() {
        String id = vue.numero.getText().strip();
        String prix = vue.prix.getText().strip().replace(',', '.');
        try {
            Integer numero = id.isEmpty() ? null : Integer.valueOf(id);
            BigDecimal maximum = prix.isEmpty() ? null : new BigDecimal(prix);
            if ((numero != null && numero <= 0) || (maximum != null && maximum.signum() < 0)) {
                throw new NumberFormatException();
            }
            criteres = new BookSearchVM(numero, vue.titre.getText().strip(), vue.auteur.getText().strip(),
                    vue.prenomAuteur.getText().strip(), vue.sujet.getText().strip(), maximum);
            actualiser("Recherche terminée.", false);
        } catch (NumberFormatException e) {
            vue.informer("Vérifiez le numéro de livre et le prix maximum (par exemple 12,50).", true);
        }
    }

    private void actualiser(String message, boolean erreur) {
        livres = List.of();
        vue.afficherLivres(livres);
        envoyer(new SELECT_BOOK(criteres), reponse -> {
            if (reponse instanceof Livres resultat) {
                livres = resultat.livres();
                vue.afficherLivres(livres);
                vue.informer(message, erreur);
            } else {
                vue.informer("Liste de livres attendue. Relancez la recherche.", true);
            }
        });
    }

    private int quantite(JSpinner champ) {
        try {
            JFormattedTextField texte = ((JSpinner.DefaultEditor) champ.getEditor()).getTextField();
            int valeur = Integer.parseInt(texte.getText().strip());
            if (valeur > 0) {
                texte.setValue(valeur);
                return valeur;
            }
        } catch (NumberFormatException e) {
            // Le texte saisi n'est pas une quantité valide.
        }
        vue.informer("La quantité doit être un entier positif.", true);
        return 0;
    }

    private void ajouter() {
        Book livre = livres.get(vue.livres.getSelectedRow());
        int nombre = quantite(vue.ajout);
        if (nombre == 0) {
            return;
        }
        envoyer(new ADD_CADDY_ITEM(livre.id(), nombre), reponse -> {
            if (reponse instanceof ResultatPanier resultat && resultat.succes()) {
                panier.ajouter(livre, nombre);
                vue.afficherPanier(panier);
                vue.ajout.setValue(1);
                actualiser("Ajout confirmé.", false);
            } else {
                actualiser("Ajout refusé. Stock insuffisant ou livre indisponible.", true);
            }
        });
    }

    private void retirer() {
        PanierVente.Ligne ligne = panier.lignes().get(vue.panier.getSelectedRow());
        int nombre = quantite(vue.retrait);
        if (nombre != 0) {
            supprimer(ligne, nombre, false);
        }
    }

    // BSPP ne prévoit pas de commande VIDER. Chaque retrait confirmé reste acquis.
    private void vider() {
        PanierVente.Ligne ligne = panier.lignes().getFirst();
        supprimer(ligne, ligne.quantite(), true);
    }

    private void supprimer(PanierVente.Ligne ligne, int nombre, boolean tout) {
        envoyer(new DEL_CADDY_ITEM(ligne.livre().id(), nombre), reponse -> {
            if (reponse instanceof ResultatPanier resultat && resultat.succes()) {
                panier.retirer(ligne, nombre);
                vue.afficherPanier(panier);
                vue.retrait.setValue(1);
                if (tout && !panier.lignes().isEmpty()) {
                    vider();
                } else {
                    actualiser(tout ? "Panier vidé. Vous pouvez continuer la vente." : "Retrait confirmé.", false);
                }
            } else {
                actualiser("Retrait refusé. Vérifiez la quantité restante dans le panier.", true);
            }
        });
    }

    private void terminer(boolean paiement) {
        Requete requete = paiement ? new PAY_CADDY(client) : new CANCEL_CADDY(client);
        envoyer(requete, reponse -> {
            if (reponse instanceof ResultatPanier resultat && resultat.succes()) {
                accueil(paiement ? "Paiement validé." : "Session annulée.");
            } else if (!paiement && panier.lignes().isEmpty() && reponse instanceof ResultatPanier) {
                // Sans premier ajout, aucun panier à supprimer. Fermer la socket libère la session.
                deconnecter();
                accueil("Session terminée sans article.");
            } else {
                vue.informer(paiement ? "Paiement refusé." : "Annulation refusée.", true);
            }
        });
    }

    private void accueil(String message) {
        client = null;
        criteres = null;
        livres = List.of();
        panier = new PanierVente();
        vue.accueil(message);
    }

    // Un seul échange en vol. Les callbacks et toutes les modifications Swing restent sur l'EDT.
    private void envoyer(Requete requete, Consumer<Reponse> suite) {
        if (occupe) {
            return;
        }
        occupe = true;
        boutons();
        vue.informer("En attente du serveur…", false);
        new SwingWorker<Reponse, Void>() {
            @Override
            protected Reponse doInBackground() throws IOException {
                if (connexion == null) {
                    connexion = new ConnexionBspp(hote, port, delaiConnexion, delaiReponse);
                }
                return connexion.echanger(requete);
            }

            @Override
            protected void done() {
                occupe = false;
                try {
                    Reponse reponse = get();
                    if (reponse instanceof Erreur erreur) {
                        vue.informer(erreur.message(), true);
                    } else {
                        suite.accept(reponse);
                    }
                } catch (ExecutionException e) {
                    System.err.printf("Client Achat : %s%n", e.getCause().getMessage());
                    interruption();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    interruption();
                } finally {
                    boutons();
                }
            }
        }.execute();
    }

    private void interruption() {
        deconnecter();
        boolean vente = client != null;
        accueil("");
        vue.informer(vente ? "Connexion perdue. Vérifiez le panier sur le serveur avant de reprendre la vente."
                : "Serveur indisponible. Vérifiez la connexion et réessayez.", true);
    }

    private void deconnecter() {
        if (connexion != null) {
            try {
                connexion.close();
            } catch (IOException e) {
                System.err.printf("Fermeture BSPP : %s%n", e.getMessage());
            }
            connexion = null;
        }
    }

    boolean peutFermer() {
        if (occupe) {
            vue.informer("Attendez la réponse du serveur avant de fermer.", true);
            return false;
        }
        if (client != null) {
            vue.informer("Validez le paiement ou annulez la session avant de fermer.", true);
            return false;
        }
        deconnecter();
        return true;
    }
}
