package org.example.achat;

import ServeurGeneriqueTCP.Logger;
import ServeurGeneriqueTCP.ServeurTCP;
import org.example.bspp.BSPP.*;
import org.example.model.dao.ConnectDB;
import org.example.model.entity.Author;
import org.example.model.entity.Book;
import org.example.model.entity.Client;
import org.example.model.entity.Subject;
import org.example.model.viewmodel.BookSearchVM;
import org.junit.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetAddress;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

public class BsppTest {
    private static final Erreur OCCUPE = new Erreur("Ce client est déjà pris en charge par un autre vendeur.");
    private static final InetAddress LOCAL = InetAddress.getLoopbackAddress();
    private static final String BASE = "jdbc:h2:mem:;MODE=MySQL;INIT=RUNSCRIPT FROM 'classpath:schema-v1.sql'";
    private final ConcurrentLinkedQueue<String> traces = new ConcurrentLinkedQueue<>();
    private final Logger journal = message -> {
        traces.add(message);
        System.out.printf("%s%n", message);
    };

    private ConnexionBspp connecter(ServeurTCP serveur) throws IOException {
        return new ConnexionBspp(LOCAL.getHostAddress(), serveur.getPort(), 3000, 5000);
    }

    @Test(timeout = 15000)
    public void deuxVendeursEtRechercheCombinee() throws Exception {
        int nouveauId;
        try (ConnectDB db = new ConnectDB(BASE, "sa", "");
             ServeurTCP serveur = ServeurAchat.demarrer(LOCAL, 0, 2, db, journal);
             ConnexionBspp a = connecter(serveur);
             ConnexionBspp b = connecter(serveur);
             var vendeurs = Executors.newFixedThreadPool(2)) {
            int existant = db.clients.create(new Client(null, "Martin", "Léa", null));
            int auteur = db.authors.create(new Author(null, "D'Arcy", "Élodie", LocalDate.of(1980, 2, 29)));
            int sujet = db.subjects.create(new Subject(null, "Informatique"));
            Author autrice = db.authors.getById(auteur);
            Subject theme = db.subjects.getById(sujet);
            BigDecimal plafond = new BigDecimal("25.00");
            int premier = db.books.create(new Book(null, autrice, theme, "Java en pratique",
                    "A", 120, 4, plafond, 2026));
            int second = db.books.create(new Book(null, autrice, theme, "Java avancé",
                    "B", 300, 2, new BigDecimal("29.90"), 2025));

            assertEquals(new NumeroClient(existant), a.echanger(new CLIENT("Martin", "Léa", false)));
            assertTrue(b.echanger(new SELECT_BOOK(null)) instanceof Erreur);
            NumeroClient cree = (NumeroClient) b.echanger(new CLIENT("Durand", "Noé", true));
            nouveauId = cree.clientId();
            assertNotEquals(existant, nouveauId);
            assertEquals("Durand", db.clients.getById(cree.clientId()).lastName());

            var filtreA = new BookSearchVM(null, "Java", "Arc", "lod", "format", plafond);
            var filtreB = new BookSearchVM(null, "avancé", null, null, null, null);
            var rechercheA = vendeurs.submit(() -> a.echanger(new SELECT_BOOK(filtreA)));
            var rechercheB = vendeurs.submit(() -> b.echanger(new SELECT_BOOK(filtreB)));
            assertEquals(new Livres(List.of(db.books.getById(premier))), rechercheA.get());
            assertEquals(new Livres(List.of(db.books.getById(second))), rechercheB.get());
            verifierSession(a, existant);
            verifierSession(b, cree.clientId());

            assertEquals(cree, b.echanger(new CLIENT("Durand", "Noé", true)));
            assertEquals(2, db.clients.load().size());
            assertTrue(a.echanger(new CLIENT("Inconnu", "Jean", false)) instanceof Erreur);
            assertTrue(a.echanger(new SELECT_BOOK(filtreA)) instanceof Erreur);
            assertEquals(new Livres(List.of(db.books.getById(second))), b.echanger(new SELECT_BOOK(filtreB)));
        }
        assertTrue(traces.stream().anyMatch(t -> t.contains("Session du client " + nouveauId + " libérée")));
    }

    private void verifierSession(ConnexionBspp vendeur, int id) {
        String attendu = "socket=%d SELECT_BOOK client=%d -> BookDAO.load".formatted(vendeur.portLocal(), id);
        assertTrue(attendu, traces.stream().anyMatch(t -> t.contains(attendu)));
    }

    @Test(timeout = 15000)
    public void creationConcurrenteEtContratPanier() throws Exception {
        try (ConnectDB db = new ConnectDB(BASE, "sa", "");
             ServeurTCP serveur = ServeurAchat.demarrer(LOCAL, 0, 2, db, journal);
             ConnexionBspp a = connecter(serveur);
             ConnexionBspp b = connecter(serveur);
             var vendeurs = Executors.newFixedThreadPool(2)) {
            CLIENT creation = new CLIENT("Dupont", "Paul", true);
            var depart = new CyclicBarrier(2);
            var premier = vendeurs.submit(() -> {
                depart.await();
                return a.echanger(creation);
            });
            var second = vendeurs.submit(() -> {
                depart.await();
                return b.echanger(creation);
            });
            var resultatA = premier.get();
            var resultatB = second.get();
            boolean aAccepte = resultatA instanceof NumeroClient;
            assertEquals(OCCUPE, aAccepte ? resultatB : resultatA);
            NumeroClient client = (NumeroClient) (aAccepte ? resultatA : resultatB);
            assertEquals(1, db.clients.load().size());
            ConnexionBspp actif = aAccepte ? a : b;
            ConnexionBspp refuse = aAccepte ? b : a;
            assertTrue(refuse.echanger(new SELECT_BOOK(null)) instanceof Erreur);
            var refus = new ResultatPanier(false);
            assertEquals(refus, actif.echanger(new ADD_CADDY_ITEM(1, 2)));
            assertEquals(refus, actif.echanger(new DEL_CADDY_ITEM(1, 1)));
            assertEquals(refus, actif.echanger(new CANCEL_CADDY(client.clientId())));
            assertEquals(refus, actif.echanger(new PAY_CADDY(client.clientId())));
            assertEquals(OCCUPE, refuse.echanger(creation));
            assertTrue(db.caddies.load().isEmpty());
            assertTrue(db.caddyItems.load().isEmpty());
        }
    }

    @Test(timeout = 15000)
    public void secondVendeurNePeutNiModifierNiPayerLaVente() throws Exception {
        try (ConnectDB db = new ConnectDB(BASE, "sa", "");
             ServeurTCP serveur = ServeurAchat.demarrer(LOCAL, 0, 2, db, journal);
             ConnexionBspp a = connecter(serveur);
             ConnexionBspp b = connecter(serveur)) {
            int id = db.clients.create(new Client(null, "Martin", "Léa", null));
            CLIENT demande = new CLIENT("Martin", "Léa", false);
            int livre = db.books.create(new Book(null, null, null, "Java", "A", 120, 3,
                    new BigDecimal("10.00"), 2026));
            int autre = db.books.create(new Book(null, null, null, "SQL", "B", 80, 1,
                    new BigDecimal("7.50"), 2026));
            var ok = new ResultatPanier(true);
            var refus = new ResultatPanier(false);
            assertEquals(new NumeroClient(id), a.echanger(demande));
            assertEquals(ok, a.echanger(new ADD_CADDY_ITEM(livre, 1)));
            assertEquals(OCCUPE, b.echanger(demande));
            assertEquals(OCCUPE, b.echanger(new CLIENT("Martin", "Léa", true)));
            assertEquals(refus, b.echanger(new ADD_CADDY_ITEM(autre, 1)));
            assertEquals(refus, b.echanger(new DEL_CADDY_ITEM(livre, 1)));
            assertEquals(refus, b.echanger(new PAY_CADDY(id)));
            assertEquals(refus, b.echanger(new CANCEL_CADDY(id)));
            assertEquals(ok, a.echanger(new PAY_CADDY(id)));
            assertEquals(1, db.caddies.load().size());
            assertTrue(db.caddies.load().getFirst().payed());
            assertEquals(new BigDecimal("10.00"), db.caddies.load().getFirst().amount());
            assertEquals(1, db.caddyItems.load().size());
            assertEquals(livre, (int) db.caddyItems.load().getFirst().bookId());
            assertEquals(1, (int) db.books.getById(autre).stockQuantity());

            assertEquals(new NumeroClient(id), b.echanger(demande));
            assertEquals(ok, b.echanger(new ADD_CADDY_ITEM(autre, 1)));
            assertEquals(ok, b.echanger(new DEL_CADDY_ITEM(autre, 1)));
            assertEquals(OCCUPE, a.echanger(demande));
            assertEquals(ok, b.echanger(new CANCEL_CADDY(id)));
            assertEquals(new NumeroClient(id), a.echanger(demande));
        }
    }

    @Test(timeout = 15000)
    public void deconnexionLibereLeClient() throws Exception {
        CountDownLatch liberation = new CountDownLatch(1);
        Logger suivi = message -> {
            journal.Trace(message);
            if (message.contains("Session du client") && message.contains("libérée")) {
                liberation.countDown();
            }
        };
        try (ConnectDB db = new ConnectDB(BASE, "sa", "");
             ServeurTCP serveur = ServeurAchat.demarrer(LOCAL, 0, 2, db, suivi);
             ConnexionBspp b = connecter(serveur)) {
            CLIENT demande = new CLIENT("Dupont", "Paul", true);
            NumeroClient numero;
            try (ConnexionBspp a = connecter(serveur)) {
                numero = (NumeroClient) a.echanger(demande);
                assertEquals(OCCUPE, b.echanger(demande));
            }
            assertTrue(liberation.await(3, TimeUnit.SECONDS));
            assertEquals(numero, b.echanger(demande));
        }
    }
}
