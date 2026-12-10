package org.example.achat;

import org.example.model.entity.Book;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Uniquement les quantités confirmées par le serveur pour la vente en cours.
final class PanierVente {
    record Ligne(Book livre, int quantite) {
        BigDecimal montant() {
            return livre.price().multiply(BigDecimal.valueOf(quantite));
        }
    }

    private final Map<Integer, Ligne> articles = new LinkedHashMap<>();

    void ajouter(Book livre, int quantite) {
        Ligne avant = articles.get(livre.id());
        int cumul = quantite + (avant == null ? 0 : avant.quantite());
        articles.put(livre.id(), new Ligne(livre, cumul));
    }

    void retirer(Ligne ligne, int quantite) {
        Book livre = ligne.livre();
        int reste = ligne.quantite() - quantite;
        if (reste == 0) {
            articles.remove(livre.id());
        } else {
            articles.put(livre.id(), new Ligne(livre, reste));
        }
    }

    List<Ligne> lignes() {
        return List.copyOf(articles.values());
    }

    BigDecimal total() {
        BigDecimal somme = BigDecimal.ZERO;
        for (Ligne ligne : articles.values()) {
            somme = somme.add(ligne.montant());
        }
        return somme;
    }
}
