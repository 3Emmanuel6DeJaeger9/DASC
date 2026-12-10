package org.example.bspp;

import ServeurGeneriqueTCP.Reponse;
import ServeurGeneriqueTCP.Requete;
import org.example.model.entity.Book;
import org.example.model.viewmodel.BookSearchVM;

import java.util.List;

public final class BSPP {
    private BSPP() {}

    public record CLIENT(String nom, String prenom, boolean nouveau) implements Requete {}
    public record SELECT_BOOK(BookSearchVM criteres) implements Requete {}
    public record ADD_CADDY_ITEM(int bookId, int quantite) implements Requete {}
    public record DEL_CADDY_ITEM(int bookId, int quantite) implements Requete {}
    public record CANCEL_CADDY(int clientId) implements Requete {}
    public record PAY_CADDY(int clientId) implements Requete {}

    public record NumeroClient(int clientId) implements Reponse {}
    public record Livres(List<Book> livres) implements Reponse {
        public Livres {
            livres = List.copyOf(livres);
        }
    }
    public record ResultatPanier(boolean succes) implements Reponse {}
    public record Erreur(String message) implements Reponse {}
}
