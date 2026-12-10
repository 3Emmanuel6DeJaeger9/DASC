package org.example.achat;

import org.example.model.dao.ConnectDB;
import org.example.model.entity.Book;
import org.example.model.entity.Caddy;
import org.example.model.entity.CaddyItem;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

final class ServicePanier {
    private final ConnectDB db;

    ServicePanier(ConnectDB db) {
        this.db = db;
    }

    boolean ajouter(int clientId, int bookId, int quantite) throws SQLException {
        if (quantite <= 0) {
            return false;
        }
        return db.transaction(() -> {
            Book livre = db.books.getById(bookId);
            if (livre == null || livre.price() == null || livre.price().signum() < 0) {
                return false;
            }
            Caddy panier = db.caddies.ouvertPour(clientId);
            CaddyItem ligne = panier == null ? null : chercherLigne(panier.id(), bookId);
            if (ligne != null && quantite > Integer.MAX_VALUE - ligne.quantity()) {
                return false;
            }
            // La condition sur le stock fait partie du même UPDATE que la réservation.
            if (!db.books.reserver(bookId, quantite)) {
                return false;
            }
            if (panier == null) {
                LocalDate date = LocalDate.now();
                int id = db.caddies.create(new Caddy(null, clientId, date, BigDecimal.ZERO, false));
                panier = new Caddy(id, clientId, date, BigDecimal.ZERO, false);
            }
            if (ligne == null) {
                db.caddyItems.create(new CaddyItem(null, panier.id(), bookId, quantite));
            } else {
                modifierQuantite(ligne, ligne.quantity() + quantite);
            }
            enregistrerMontant(panier, db.caddyItems.duPanier(panier.id()), false);
            return true;
        });
    }

    boolean retirer(int clientId, int bookId, int quantite) throws SQLException {
        if (quantite <= 0) {
            return false;
        }
        return db.transaction(() -> {
            Caddy panier = db.caddies.ouvertPour(clientId);
            if (panier == null) {
                return false;
            }
            CaddyItem ligne = chercherLigne(panier.id(), bookId);
            if (ligne == null || quantite > ligne.quantity()) {
                return false;
            }
            if (quantite == ligne.quantity()) {
                verifierEcriture(db.caddyItems.delete(ligne.id()));
            } else {
                modifierQuantite(ligne, ligne.quantity() - quantite);
            }
            verifierEcriture(db.books.restituer(bookId, quantite));
            enregistrerMontant(panier, db.caddyItems.duPanier(panier.id()), false);
            return true;
        });
    }

    boolean annuler(int clientId) throws SQLException {
        return db.transaction(() -> {
            Caddy panier = db.caddies.ouvertPour(clientId);
            if (panier == null) {
                return false;
            }
            for (CaddyItem ligne : db.caddyItems.duPanier(panier.id())) {
                verifierLigne(ligne);
                verifierEcriture(db.books.restituer(ligne.bookId(), ligne.quantity()));
                verifierEcriture(db.caddyItems.delete(ligne.id()));
            }
            verifierEcriture(db.caddies.delete(panier.id()));
            return true;
        });
    }

    boolean payer(int clientId) throws SQLException {
        return db.transaction(() -> {
            Caddy panier = db.caddies.ouvertPour(clientId);
            if (panier == null) {
                return false;
            }
            List<CaddyItem> lignes = db.caddyItems.duPanier(panier.id());
            if (lignes.isEmpty()) {
                return false;
            }
            enregistrerMontant(panier, lignes, true);
            return true;
        });
    }

    private CaddyItem chercherLigne(int panierId, int bookId) throws SQLException {
        for (CaddyItem ligne : db.caddyItems.duPanier(panierId)) {
            verifierLigne(ligne);
            if (ligne.bookId() == bookId) {
                return ligne;
            }
        }
        return null;
    }

    private void modifierQuantite(CaddyItem ligne, int quantite) throws SQLException {
        verifierEcriture(db.caddyItems.update(new CaddyItem(ligne.id(), ligne.caddyId(),
                ligne.bookId(), quantite)));
    }

    private void enregistrerMontant(Caddy panier, List<CaddyItem> lignes, boolean paye) throws SQLException {
        // La V1 ne conserve pas de prix unitaire dans caddy_items.
        BigDecimal total = BigDecimal.ZERO;
        for (CaddyItem ligne : lignes) {
            verifierLigne(ligne);
            Book livre = db.books.getById(ligne.bookId());
            if (livre == null || livre.price() == null || livre.price().signum() < 0) {
                throw new SQLException("Prix du livre indisponible.");
            }
            total = total.add(livre.price().multiply(BigDecimal.valueOf(ligne.quantity())));
        }
        if (paye || panier.amount() == null || total.compareTo(panier.amount()) != 0) {
            verifierEcriture(db.caddies.update(new Caddy(panier.id(), panier.clientId(), panier.date(), total, paye)));
        }
    }

    private static void verifierLigne(CaddyItem ligne) throws SQLException {
        if (ligne.bookId() == null || ligne.quantity() == null || ligne.quantity() <= 0) {
            throw new SQLException("Ligne de panier invalide.");
        }
    }

    // Après la première écriture, une anomalie doit provoquer le rollback de toute l'opération.
    private static void verifierEcriture(boolean succes) throws SQLException {
        if (!succes) {
            throw new SQLException("Écriture du panier impossible.");
        }
    }
}
