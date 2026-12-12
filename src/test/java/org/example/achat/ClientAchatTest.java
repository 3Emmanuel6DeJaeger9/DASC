package org.example.achat;

import ServeurGeneriqueTCP.ServeurTCP;
import org.example.bspp.BSPP.*;
import org.example.model.dao.ConnectDB;
import org.example.model.entity.Book;
import org.example.model.entity.Client;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.math.BigDecimal;
import java.net.InetAddress;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.*;

public class ClientAchatTest {
    private static final String BASE = "jdbc:h2:mem:;MODE=MySQL;INIT=RUNSCRIPT FROM 'classpath:schema-v1.sql'";
    private volatile CountDownLatch rechercheRecue = new CountDownLatch(1);
    private ConnectDB db;
    private ServeurTCP serveur;
    private VueAchat vue;
    private ControleurAchat controleur;
    private int java, sql, client;

    @Before
    public void ouvrir() throws Exception {
        db = new ConnectDB(BASE, "sa", "");
        client = db.clients.create(new Client(null, "Martin", "Léa", null));
        java = db.books.create(new Book(null, null, null, "Java", "A", 120, 3, new BigDecimal("10.00"), 2026));
        sql = db.books.create(new Book(null, null, null, "SQL", "B", 80, 1, new BigDecimal("7.50"), 2025));
        InetAddress local = InetAddress.getLoopbackAddress();
        serveur = ServeurAchat.demarrer(local, 0, 2, db, message -> {
            if (message.contains("-> BookDAO.load")) {
                rechercheRecue.countDown();
            }
        });
        SwingUtilities.invokeAndWait(() -> {
            vue = new VueAchat();
            controleur = new ControleurAchat(vue, local.getHostAddress(), serveur.getPort(), 3000, 5000);
        });
    }

    @After
    public void fermer() throws Exception {
        try (ConnectDB base = db; ServeurTCP tcp = serveur) {
            SwingUtilities.invokeAndWait(() -> controleur.peutFermer());
        }
    }

    // Les clics ont lieu sur l'EDT, seule la méthode de test attend la fin des échanges.
    private void action(Runnable clic) throws Exception {
        SwingUtilities.invokeAndWait(clic);
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        AtomicBoolean termine = new AtomicBoolean();
        while (System.nanoTime() < limite) {
            SwingUtilities.invokeAndWait(() -> termine.set(vue.accueillir.isEnabled() || vue.annuler.isEnabled()));
            if (termine.get()) {
                return;
            }
            Thread.sleep(10);
        }
        fail("Le client attend toujours la réponse BSPP.");
    }

    private void identifier(boolean nouveau) throws Exception {
        action(() -> {
            vue.nom.setText(nouveau ? "Durand" : "Martin");
            vue.prenom.setText(nouveau ? "Noé" : "Léa");
            vue.nouveau.setSelected(nouveau);
            vue.accueillir.doClick(0);
        });
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(vue.rechercher.isEnabled());
            assertEquals(2, vue.livres.getRowCount());
        });
    }

    private void ajouter(int ligne, int nombre) throws Exception {
        action(() -> {
            vue.livres.setRowSelectionInterval(ligne, ligne);
            vue.ajout.setValue(nombre);
            vue.ajouter.doClick(0);
        });
    }

    private void verifierAccueil() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(vue.accueillir.isEnabled());
            assertFalse(vue.nouveau.isSelected());
            assertEquals("Accueil", vue.identite.getText());
            assertEquals("", vue.nom.getText());
            assertEquals("", vue.prenom.getText());
            vue.filtres.forEach(champ -> assertEquals("", champ.getText()));
            assertEquals(0, vue.livres.getRowCount());
            assertEquals(0, vue.panier.getRowCount());
            assertEquals(-1, vue.livres.getSelectedRow());
            assertEquals(-1, vue.panier.getSelectedRow());
            assertEquals(1, vue.ajout.getValue());
            assertEquals(1, vue.retrait.getValue());
            assertTrue(vue.total.getText().contains("0,00"));
            assertFalse(vue.payer.isEnabled());
            assertFalse(vue.annuler.isEnabled());
        });
    }

    @Test(timeout = 20000)
    public void viderContinuerPuisAnnuler() throws Exception {
        identifier(false);
        action(() -> {
            vue.livres.setRowSelectionInterval(0, 0);
            ((JSpinner.DefaultEditor) vue.ajout.getEditor()).getTextField().setText("1,5");
            vue.ajouter.doClick(0);
        });
        assertTrue(db.caddies.load().isEmpty());
        action(() -> {
            ((JSpinner.DefaultEditor) vue.ajout.getEditor()).getTextField().setText("2");
            vue.ajouter.doClick(0);
        });
        SwingUtilities.invokeAndWait(() -> assertEquals("1",
                ((JSpinner.DefaultEditor) vue.ajout.getEditor()).getTextField().getText()));
        ajouter(1, 1);
        SwingUtilities.invokeAndWait(() -> assertTrue(vue.total.getText().contains("27,50")));
        action(() -> {
            vue.panier.setRowSelectionInterval(0, 0);
            vue.retirer.doClick(0);
        });
        assertEquals(2, (int) db.books.getById(java).stockQuantity());
        SwingUtilities.invokeAndWait(() -> assertEquals(1, vue.panier.getValueAt(0, 3)));
        int panier = db.caddies.ouvertPour(client).id();
        action(() -> vue.vider.doClick(0));
        SwingUtilities.invokeAndWait(() -> {
            assertEquals("Client n° " + client, vue.identite.getText());
            assertEquals("Martin", vue.nom.getText());
            assertEquals(0, vue.panier.getRowCount());
            assertTrue(vue.total.getText().contains("0,00"));
            assertTrue(vue.rechercher.isEnabled());
            assertFalse(vue.payer.isEnabled());
        });
        assertEquals(3, (int) db.books.getById(java).stockQuantity());
        assertEquals(1, (int) db.books.getById(sql).stockQuantity());
        assertTrue(db.caddyItems.load().isEmpty());
        assertEquals(new BigDecimal("0.00"), db.caddies.getById(panier).amount());
        ajouter(0, 1);
        assertEquals(panier, (int) db.caddies.ouvertPour(client).id());
        action(() -> {
            vue.titre.setText("Java");
            vue.retrait.setValue(2);
            vue.annuler.doClick(0);
        });
        verifierAccueil();
        assertTrue(db.caddies.load().isEmpty());
        assertTrue(db.caddyItems.load().isEmpty());
        assertEquals(3, (int) db.books.getById(java).stockQuantity());
    }

    @Test(timeout = 20000)
    public void nouveauClientRefusDeStockPuisPaiement() throws Exception {
        identifier(true);
        assertEquals(2, db.clients.load().size());
        action(() -> {
            vue.titre.setText("Ja");
            vue.prix.setText("10,00");
            vue.rechercher.doClick(0);
        });
        SwingUtilities.invokeAndWait(() -> assertEquals(1, vue.livres.getRowCount()));
        // Un autre vendeur a réservé deux exemplaires depuis la recherche.
        assertTrue(db.books.reserver(java, 2));
        ajouter(0, 2);
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(vue.message.getText().contains("Stock insuffisant"));
            assertEquals(1, vue.livres.getValueAt(0, 7));
            assertEquals(0, vue.panier.getRowCount());
        });
        assertTrue(db.caddies.load().isEmpty());
        ajouter(0, 1);
        action(() -> vue.payer.doClick(0));
        verifierAccueil();
        var paye = db.caddies.load().getFirst();
        assertTrue(paye.payed());
        assertNotEquals(client, (int) paye.clientId());
        assertEquals(new BigDecimal("10.00"), paye.amount());
        assertEquals(0, (int) db.books.getById(java).stockQuantity());
        identifier(false);
        SwingUtilities.invokeAndWait(() -> assertEquals(0, vue.panier.getRowCount()));
        action(() -> vue.annuler.doClick(0));
        verifierAccueil();
        assertEquals(paye, db.caddies.getById(paye.id()));
    }

    @Test(timeout = 15000)
    public void accueilRefusePuisAutoriseApresAnnulation() throws Exception {
        try (ConnexionBspp autre = new ConnexionBspp(InetAddress.getLoopbackAddress().getHostAddress(),
                serveur.getPort(), 3000, 5000)) {
            assertEquals(new NumeroClient(client), autre.echanger(new CLIENT("Martin", "Léa", false)));
            assertEquals(new ResultatPanier(true), autre.echanger(new ADD_CADDY_ITEM(java, 1)));
            action(() -> {
                vue.nom.setText("Martin");
                vue.prenom.setText("Léa");
                vue.accueillir.doClick(0);
            });
            SwingUtilities.invokeAndWait(() -> {
                assertTrue(vue.message.getText().contains("déjà pris en charge"));
                assertTrue(vue.accueillir.isEnabled());
                assertFalse(vue.rechercher.isEnabled());
                assertFalse(vue.payer.isEnabled());
                assertEquals(0, vue.panier.getRowCount());
            });
            assertEquals(new ResultatPanier(true), autre.echanger(new CANCEL_CADDY(client)));
            action(() -> vue.accueillir.doClick(0));
            SwingUtilities.invokeAndWait(() -> assertTrue(vue.rechercher.isEnabled()));
            action(() -> vue.annuler.doClick(0));
            verifierAccueil();
        }
    }

    @Test(timeout = 15000)
    public void attenteReseauEtAnnulationSansPremierAjout() throws Exception {
        action(() -> {
            vue.nom.setText("Inconnu");
            vue.prenom.setText("Jean");
            vue.accueillir.doClick(0);
        });
        SwingUtilities.invokeAndWait(() -> assertTrue(vue.message.getText().contains("introuvable")));
        identifier(false);
        // Bloquer une nouvelle recherche sur le verrou JDBC et prouver que l'EDT répond toujours.
        CountDownLatch vivant = new CountDownLatch(1);
        rechercheRecue = new CountDownLatch(1);
        synchronized (db) {
            SwingUtilities.invokeLater(() -> {
                vue.rechercher.doClick(0);
                if (!vue.rechercher.isEnabled() && !vue.annuler.isEnabled()) {
                    vivant.countDown();
                }
            });
            assertTrue(rechercheRecue.await(2, TimeUnit.SECONDS));
            assertTrue(vivant.await(2, TimeUnit.SECONDS));
        }
        action(() -> {});
        action(() -> vue.annuler.doClick(0));
        verifierAccueil();
        assertTrue(db.caddies.load().isEmpty());
        identifier(false);
        action(() -> vue.annuler.doClick(0));
        verifierAccueil();
    }
}
