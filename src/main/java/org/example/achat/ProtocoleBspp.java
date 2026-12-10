package org.example.achat;

import ServeurGeneriqueTCP.Logger;
import ServeurGeneriqueTCP.Protocole;
import ServeurGeneriqueTCP.Reponse;
import ServeurGeneriqueTCP.Requete;
import org.example.bspp.BSPP.*;
import org.example.model.dao.ConnectDB;
import org.example.model.entity.Book;
import org.example.model.entity.Client;

import java.net.Socket;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ProtocoleBspp implements Protocole {
    private final ConnectDB db;
    private final Logger logger;
    private final ServicePanier paniers;
    private final Map<Socket, Integer> sessions = new ConcurrentHashMap<>();

    public ProtocoleBspp(ConnectDB db, Logger logger) {
        this.db = db;
        this.logger = logger;
        this.paniers = new ServicePanier(db);
    }

    @Override
    public String getNom() {
        return "BSPP";
    }

    @Override
    public Reponse TraiteRequete(Requete requete, Socket socket) {
        try {
            if (requete instanceof CLIENT demande) {
                return identifier(socket, demande);
            }
            Integer clientId = sessions.get(socket);
            if (clientId == null) {
                if (requete instanceof SELECT_BOOK) {
                    return new Erreur("Identifiez un client avant cette opération.");
                }
                return new ResultatPanier(false);
            }
            if (requete instanceof SELECT_BOOK recherche) {
                trace(socket, "SELECT_BOOK client=%d -> BookDAO.load", clientId);
                List<Book> livres = db.books.load(recherche.criteres());
                trace(socket, "BookDAO -> %d livre(s) pour le client %d", livres.size(), clientId);
                return new Livres(livres);
            }
            boolean succes;
            if (requete instanceof ADD_CADDY_ITEM ajout) {
                succes = paniers.ajouter(clientId, ajout.bookId(), ajout.quantite());
            } else if (requete instanceof DEL_CADDY_ITEM retrait) {
                succes = paniers.retirer(clientId, retrait.bookId(), retrait.quantite());
            } else if (requete instanceof CANCEL_CADDY annulation) {
                succes = annulation.clientId() == clientId && paniers.annuler(clientId);
            } else if (requete instanceof PAY_CADDY paiement) {
                succes = paiement.clientId() == clientId && paniers.payer(clientId);
            } else {
                return new Erreur("Commande BSPP inconnue.");
            }
            if (succes && (requete instanceof CANCEL_CADDY || requete instanceof PAY_CADDY)) {
                sessions.remove(socket);
            }
            trace(socket, "%s client=%d -> %s", requete.getClass().getSimpleName(), clientId,
                    succes ? "validé" : "refusé");
            return new ResultatPanier(succes);
        } catch (SQLException e) {
            trace(socket, "Erreur JDBC, état SQL %s, code %d", e.getSQLState(), e.getErrorCode());
            return new Erreur("Opération impossible en base de données.");
        }
    }

    private Reponse identifier(Socket socket, CLIENT demande) throws SQLException {
        // Une identification refusée ne doit jamais laisser le vendeur sur le client précédent.
        sessions.remove(socket);
        if (!nomValide(demande.nom()) || !nomValide(demande.prenom())) {
            return new Erreur("Nom et prénom obligatoires, 20 caractères maximum chacun.");
        }
        String nom = demande.nom().strip();
        String prenom = demande.prenom().strip();
        Reponse resultat = db.transaction(() -> {
            trace(socket, "CLIENT -> ClientDAO.rechercherParNom");
            List<Client> clients = db.clients.rechercherParNom(nom, prenom);
            if (clients.size() > 1) {
                return new Erreur("Plusieurs clients portent ce nom et ce prénom.");
            }
            if (!clients.isEmpty()) {
                return new NumeroClient(clients.getFirst().id());
            }
            if (!demande.nouveau()) {
                return new Erreur("Client introuvable.");
            }
            trace(socket, "CLIENT -> ClientDAO.create");
            return new NumeroClient(db.clients.create(new Client(null, nom, prenom, null)));
        });
        if (resultat instanceof NumeroClient numero) {
            sessions.put(socket, numero.clientId());
            trace(socket, "CLIENT actif=%d", numero.clientId());
        }
        return resultat;
    }

    private static boolean nomValide(String texte) {
        if (texte == null || texte.isBlank()) {
            return false;
        }
        String nom = texte.strip();
        return nom.codePointCount(0, nom.length()) <= 20;
    }

    @Override
    public void deconnexion(Socket socket) {
        Integer id = sessions.remove(socket);
        if (id != null) {
            trace(socket, "Session du client %d libérée", id);
        }
    }

    private void trace(Socket socket, String format, Object... valeurs) {
        logger.Trace("[%s] socket=%d %s".formatted(Thread.currentThread().getName(),
                socket.getPort(), format.formatted(valeurs)));
    }
}
