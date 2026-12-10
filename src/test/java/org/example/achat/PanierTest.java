package org.example.achat;

import ServeurGeneriqueTCP.ServeurTCP;
import org.example.bspp.BSPP.*;
import org.example.model.dao.ConnectDB;
import org.example.model.entity.Book;
import org.example.model.entity.Caddy;
import org.example.model.entity.CaddyItem;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.math.BigDecimal;
import java.net.InetAddress;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;

import static org.junit.Assert.*;

public class PanierTest {
    private static final InetAddress LOCAL = InetAddress.getLoopbackAddress();
    private static final ResultatPanier OK = new ResultatPanier(true);
    private static final ResultatPanier REFUS = new ResultatPanier(false);
    private ConnectDB db;
    private ConnectDB controle;
    private ServeurTCP serveur;
    private ConnexionBspp a;
    private int client;

    @Before
    public void demarrer() throws Exception {
        String url = "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL";
        db = new ConnectDB(url + ";INIT=RUNSCRIPT FROM 'classpath:schema-v1.sql'", "sa", "");
        // Réservée au test, cette connexion ne voit que les écritures validées du serveur.
        controle = new ConnectDB(url, "sa", "");
        serveur = ServeurAchat.demarrer(LOCAL, 0, 2, db, message -> System.out.printf("%s%n", message));
        a = connecter();
        client = ((NumeroClient) a.echanger(new CLIENT("Martin", "Léa", true))).clientId();
    }

    @After
    public void fermer() throws Exception {
        try (ConnectDB base = db; ConnectDB lecture = controle; ServeurTCP tcp = serveur;
             ConnexionBspp vendeur = a) {
            // Fermeture en ordre inverse, même en cas d'échec du test.
        }
    }

    private ConnexionBspp connecter() throws Exception {
        return new ConnexionBspp(LOCAL.getHostAddress(), serveur.getPort(), 3000, 5000);
    }

    private int livre(int stock, String prix) throws Exception {
        return db.books.create(new Book(null, null, null, "Java", "A", 120, stock, new BigDecimal(prix), 2026));
    }

    private void verifierTables(int livre, int stock, int paniers, int lignes) throws Exception {
        int actuel = controle.books.getById(livre).stockQuantity();
        var caddies = controle.caddies.load();
        var articles = controle.caddyItems.load();
        System.out.printf("[Tables] livre=%d stock=%d caddies=%s caddy_items=%s%n",
                livre, actuel, caddies, articles);
        assertEquals(stock, actuel);
        assertEquals(paniers, caddies.size());
        assertEquals(lignes, articles.size());
    }

    private int verifierPanier(int proprietaire, int livre, int quantite, String montant, boolean paye)
            throws Exception {
        Caddy panier = controle.caddies.load().stream().filter(p -> p.payed() == paye).findFirst().orElseThrow();
        assertEquals(proprietaire, (int) panier.clientId());
        assertEquals(new BigDecimal(montant), panier.amount());
        var lignes = controle.caddyItems.duPanier(panier.id());
        assertEquals(1, lignes.size());
        CaddyItem ligne = lignes.getFirst();
        assertEquals(livre, (int) ligne.bookId());
        assertEquals(quantite, (int) ligne.quantity());
        return panier.id();
    }

    @Test(timeout = 15000)
    public void ajoutRetraitAnnulation() throws Exception {
        int id = livre(3, "10.00");
        verifierTables(id, 3, 0, 0);
        assertEquals(OK, a.echanger(new ADD_CADDY_ITEM(id, 2)));
        verifierTables(id, 1, 1, 1);
        int panier = verifierPanier(client, id, 2, "20.00", false);
        assertEquals(OK, a.echanger(new DEL_CADDY_ITEM(id, 1)));
        verifierTables(id, 2, 1, 1);
        assertEquals(panier, verifierPanier(client, id, 1, "10.00", false));
        assertEquals(OK, a.echanger(new CANCEL_CADDY(client)));
        assertEquals(REFUS, a.echanger(new ADD_CADDY_ITEM(id, 1)));
        verifierTables(id, 3, 0, 0);
    }

    @Test(timeout = 15000)
    public void dernierExemplaire() throws Exception {
        int id = livre(1, "10.00");
        try (ConnexionBspp b = connecter(); var vendeurs = Executors.newFixedThreadPool(2)) {
            int autre = ((NumeroClient) b.echanger(new CLIENT("Durand", "Noé", true))).clientId();
            assertNotEquals(client, autre);
            var depart = new CyclicBarrier(2);
            var premier = vendeurs.submit(() -> {
                depart.await();
                return a.echanger(new ADD_CADDY_ITEM(id, 1));
            });
            var second = vendeurs.submit(() -> {
                depart.await();
                return b.echanger(new ADD_CADDY_ITEM(id, 1));
            });
            var resultatA = premier.get();
            var resultatB = second.get();
            System.out.printf("[BSPP] A=%s B=%s%n", resultatA, resultatB);
            assertTrue(OK.equals(resultatA) || REFUS.equals(resultatA));
            boolean gagneA = OK.equals(resultatA);
            assertEquals(gagneA ? REFUS : OK, resultatB);
            verifierTables(id, 0, 1, 1);
            verifierPanier(gagneA ? client : autre, id, 1, "10.00", false);
        }
    }

    @Test(timeout = 15000)
    public void paiementPuisNouvelleSession() throws Exception {
        int id = livre(3, "10.00");
        assertEquals(OK, a.echanger(new ADD_CADDY_ITEM(id, 1)));
        assertEquals(OK, a.echanger(new PAY_CADDY(client)));
        assertEquals(REFUS, a.echanger(new ADD_CADDY_ITEM(id, 1)));
        verifierTables(id, 2, 1, 1);
        int paye = verifierPanier(client, id, 1, "10.00", true);
        try (ConnexionBspp b = connecter()) {
            assertEquals(new NumeroClient(client), b.echanger(new CLIENT("Martin", "Léa", false)));
            assertEquals(REFUS, b.echanger(new CANCEL_CADDY(client)));
            assertEquals(OK, b.echanger(new ADD_CADDY_ITEM(id, 2)));
            verifierTables(id, 0, 2, 2);
            assertNotEquals(paye, verifierPanier(client, id, 2, "20.00", false));
            assertEquals(OK, b.echanger(new CANCEL_CADDY(client)));
            verifierTables(id, 2, 1, 1);
            assertEquals(paye, verifierPanier(client, id, 1, "10.00", true));
        }
    }

    @Test(timeout = 15000)
    public void refusCumulEtRetraitComplet() throws Exception {
        int id = livre(3, "7.35");
        assertEquals(REFUS, a.echanger(new ADD_CADDY_ITEM(id, 0)));
        assertEquals(REFUS, a.echanger(new ADD_CADDY_ITEM(id, -1)));
        assertEquals(REFUS, a.echanger(new ADD_CADDY_ITEM(id, 4)));
        verifierTables(id, 3, 0, 0);
        assertEquals(OK, a.echanger(new ADD_CADDY_ITEM(id, 1)));
        assertEquals(OK, a.echanger(new ADD_CADDY_ITEM(id, 1)));
        assertEquals(REFUS, a.echanger(new DEL_CADDY_ITEM(id, -1)));
        assertEquals(REFUS, a.echanger(new DEL_CADDY_ITEM(id, 3)));
        assertEquals(REFUS, a.echanger(new PAY_CADDY(client + 1)));
        assertEquals(REFUS, a.echanger(new CANCEL_CADDY(client + 1)));
        verifierTables(id, 1, 1, 1);
        int panier = verifierPanier(client, id, 2, "14.70", false);
        assertEquals(OK, a.echanger(new DEL_CADDY_ITEM(id, 2)));
        assertEquals(REFUS, a.echanger(new PAY_CADDY(client)));
        verifierTables(id, 3, 1, 0);
        assertEquals(new BigDecimal("0.00"), controle.caddies.getById(panier).amount());
        assertEquals(OK, a.echanger(new CANCEL_CADDY(client)));
        verifierTables(id, 3, 0, 0);
    }

    @Test(timeout = 15000)
    public void annulationDePlusieursLivres() throws Exception {
        int premier = livre(3, "7.35");
        int second = livre(1, "10.00");
        assertEquals(OK, a.echanger(new ADD_CADDY_ITEM(premier, 2)));
        assertEquals(OK, a.echanger(new ADD_CADDY_ITEM(second, 1)));
        verifierTables(premier, 1, 1, 2);
        verifierTables(second, 0, 1, 2);
        assertEquals(new BigDecimal("24.70"), controle.caddies.load().getFirst().amount());
        assertEquals(OK, a.echanger(new CANCEL_CADDY(client)));
        verifierTables(premier, 3, 0, 0);
        verifierTables(second, 1, 0, 0);
    }

    @Test(timeout = 15000)
    public void erreurApresReservationAnnuleTout() throws Exception {
        // Le prix tient dans DECIMAL(10,2), le montant de deux exemplaires dépasse sa capacité.
        int id = livre(3, "99999999.99");
        assertTrue(a.echanger(new ADD_CADDY_ITEM(id, 2)) instanceof Erreur);
        verifierTables(id, 3, 0, 0);
        assertEquals(OK, a.echanger(new ADD_CADDY_ITEM(id, 1)));
        verifierTables(id, 2, 1, 1);
        verifierPanier(client, id, 1, "99999999.99", false);
    }
}
