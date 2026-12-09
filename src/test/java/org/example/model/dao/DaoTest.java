package org.example.model.dao;

import org.example.model.entity.Author;
import org.example.model.entity.Book;
import org.example.model.entity.Caddy;
import org.example.model.entity.CaddyItem;
import org.example.model.entity.Client;
import org.example.model.entity.Employee;
import org.example.model.entity.Subject;
import org.example.model.viewmodel.AuthorSearchVM;
import org.example.model.viewmodel.BookSearchVM;
import org.example.model.viewmodel.SubjectSearchVM;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

public class DaoTest {
    private ConnectDB db;
    private static final LocalDate DATE = LocalDate.of(1980, 2, 29);
    private static final BigDecimal PRIX = new BigDecimal("19.90");

    @Before
    public void ouvrirBaseVide() throws SQLException {
        // Base privée en mémoire, indépendante des fichiers de configuration des applications.
        db = new ConnectDB("jdbc:h2:mem:;MODE=MySQL;INIT=RUNSCRIPT FROM 'classpath:schema-v1.sql'", "sa", "");
    }

    @After
    public void fermer() throws SQLException {
        if (db != null) {
            db.close();
        }
    }

    @Test
    public void crudDesSeptTables() throws SQLException {
        int a = db.authors.create(new Author(null, "Durand", "Léa", DATE));
        int s = db.subjects.create(new Subject(null, "Roman"));
        assertTrue(a > 0 && s > 0);
        Author auteur = new Author(a, "Durand", "Léa", DATE);
        Subject sujet = new Subject(s, "Roman");
        assertEquals(auteur, db.authors.getById(a));
        assertEquals(sujet, db.subjects.getById(s));
        int livre = db.books.create(new Book(null, auteur, sujet, "L'été", "978", 250, 3, PRIX, 2025));
        assertEquals(new Book(livre, auteur, sujet, "L'été", "978", 250, 3, PRIX, 2025), db.books.getById(livre));

        int e = db.employees.create(new Employee(null, "test", "fictif"));
        int c = db.clients.create(new Client(null, "Remy", "Jo", null));
        int panier = db.caddies.create(new Caddy(null, c, DATE, PRIX, false));
        int ligne = db.caddyItems.create(new CaddyItem(null, panier, livre, 1));
        assertEquals(new Employee(e, "test", "fictif"), db.employees.getById(e));
        assertEquals(new Client(c, "Remy", "Jo", null), db.clients.getById(c));
        assertEquals(new Caddy(panier, c, DATE, PRIX, false), db.caddies.getById(panier));
        assertEquals(new CaddyItem(ligne, panier, livre, 1), db.caddyItems.getById(ligne));

        assertTrue(db.authors.update(new Author(a, "Martin", "Léa", DATE)));
        assertTrue(db.subjects.update(new Subject(s, "Histoire")));
        assertTrue(db.books.update(new Book(livre, auteur, sujet, "L'été", "978", 250, 2, PRIX, 2025)));
        assertTrue(db.employees.update(new Employee(e, "vendeur", "fictif")));
        assertTrue(db.clients.update(new Client(c, "Remy", "Jo", "Liège")));
        assertTrue(db.caddies.update(new Caddy(panier, c, DATE, new BigDecimal("39.80"), true)));
        assertTrue(db.caddyItems.update(new CaddyItem(ligne, panier, livre, 2)));
        Book modifie = db.books.getById(livre);
        assertEquals("Martin", modifie.author().lastName());
        assertEquals("Histoire", modifie.subject().name());
        assertEquals(Integer.valueOf(2), modifie.stockQuantity());
        assertEquals("vendeur", db.employees.getById(e).login());
        assertEquals("Liège", db.clients.getById(c).address());
        assertTrue(db.caddies.getById(panier).payed());
        assertEquals(Integer.valueOf(2), db.caddyItems.getById(ligne).quantity());

        assertTrue(db.caddyItems.delete(ligne));
        assertTrue(db.caddies.delete(panier));
        assertTrue(db.clients.delete(c));
        assertTrue(db.employees.delete(e));
        assertTrue(db.books.delete(livre));
        assertTrue(db.subjects.delete(s));
        assertTrue(db.authors.delete(a));
        assertNull(db.books.getById(livre));
        assertFalse(db.books.delete(livre));
    }

    @Test
    public void filtresCombinesEtCaracteresSpeciaux() throws SQLException {
        int a = db.authors.create(new Author(null, "D'Arcy", "Élodie", DATE));
        int s = db.subjects.create(new Subject(null, "Roman"));
        db.subjects.create(new Subject(null, "Roman policier"));
        db.authors.create(new Author(null, "D'Arcy", "Paul", null));
        Author auteur = db.authors.getById(a);
        Subject sujet = db.subjects.getById(s);
        assertEquals(List.of(sujet), db.subjects.load(new SubjectSearchVM(null, "Roman")));
        assertTrue(db.subjects.load(new SubjectSearchVM(s, "Roman policier")).isEmpty());
        assertEquals(List.of(auteur), db.authors.load(new AuthorSearchVM(null, "'Arc", "lod")));
        assertTrue(db.authors.load(new AuthorSearchVM(a, null, "Paul")).isEmpty());

        int id = db.books.create(new Book(null, auteur, sujet, "100%_été", "A", 10, 4, PRIX, 2026));
        db.books.create(new Book(null, auteur, sujet, "100x été", "B", 10, 4, PRIX, 2026));
        Book livre = db.books.getById(id);
        var filtre = new BookSearchVM(id, "été", "'Arc", "lod", "oma", PRIX);
        assertEquals(List.of(livre), db.books.load(filtre));
        assertEquals(List.of(livre), db.books.load(new BookSearchVM(null, "%_", null, null, null, null)));
        assertTrue(db.books.load(new BookSearchVM(null, null, null, null, null, new BigDecimal("19.89"))).isEmpty());
        assertTrue(db.books.load(new BookSearchVM(id, null, null, "Paul", null, null)).isEmpty());
        assertTrue(db.books.load(new BookSearchVM(id, null, null, null, "Science", null)).isEmpty());
        assertTrue(db.books.load(new BookSearchVM(null, "' OR 1=1 --", null, null, null, null)).isEmpty());
        assertEquals(2, db.books.load().size());
    }

    @Test
    public void valeursNullesDuSchema() throws SQLException {
        int id = db.books.create(new Book(null, null, null, "Incomplet", null, null, null, null, null));
        assertEquals(new Book(id, null, null, "Incomplet", null, null, null, null, null), db.books.getById(id));
        int panier = db.caddies.create(new Caddy(null, null, null, null, null));
        assertEquals(new Caddy(panier, null, null, null, null), db.caddies.getById(panier));
    }

    @Test
    public void rollbackPuisCommitEntreDao() throws SQLException {
        assertThrows(SQLException.class, () -> db.transaction(() -> {
            db.clients.create(new Client(null, "Client", "Test", null));
            return db.caddies.create(new Caddy(null, -1, DATE, PRIX, false));
        }));
        assertTrue(db.clients.load().isEmpty());
        assertTrue(db.caddies.load().isEmpty());
        int id = db.transaction(() -> {
            int client = db.clients.create(new Client(null, "Client", "Test", null));
            return db.caddies.create(new Caddy(null, client, DATE, PRIX, false));
        });
        assertEquals(db.clients.load().getFirst().id(), db.caddies.getById(id).clientId());
    }

    @Test(timeout = 10000)
    public void autreDaoBloqueJusquAuRollback() throws Exception {
        CountDownLatch depart = new CountDownLatch(1);
        FutureTask<List<Subject>> lecture = new FutureTask<>(() -> {
            depart.countDown();
            return db.subjects.load();
        });
        Thread lecteur = new Thread(lecture, "lecteur");
        assertThrows(IllegalStateException.class, () -> db.transaction(() -> {
            db.subjects.create(new Subject(null, "Provisoire"));
            db.clients.create(new Client(null, "Test", "Test", null));
            lecteur.start();
            attendreBlocage(lecteur, depart);
            throw new IllegalStateException("Annulation volontaire");
        }));
        assertTrue(lecture.get(2, TimeUnit.SECONDS).isEmpty());
        assertTrue(db.clients.load().isEmpty());
    }

    private static void attendreBlocage(Thread lecteur, CountDownLatch depart) {
        try {
            assertTrue(depart.await(2, TimeUnit.SECONDS));
            long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
            while (lecteur.getState() != Thread.State.BLOCKED && System.nanoTime() < limite) {
                Thread.sleep(5);
            }
            assertEquals(Thread.State.BLOCKED, lecteur.getState());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }
}
