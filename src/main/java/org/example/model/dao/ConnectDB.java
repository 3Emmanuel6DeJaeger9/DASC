package org.example.model.dao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class ConnectDB implements AutoCloseable {
    private final Connection connexion;
    public final AuthorDAO authors = new AuthorDAO(this);
    public final SubjectDAO subjects = new SubjectDAO(this);
    public final BookDAO books = new BookDAO(this);
    public final EmployeeDAO employees = new EmployeeDAO(this);
    public final ClientDAO clients = new ClientDAO(this);
    public final CaddyDAO caddies = new CaddyDAO(this);
    public final CaddyItemDAO caddyItems = new CaddyItemDAO(this);

    public ConnectDB(String url, String utilisateur, String motDePasse) throws SQLException {
        connexion = DriverManager.getConnection(url, utilisateur, motDePasse);
    }

    @FunctionalInterface
    public interface Operation<T> {
        T executer() throws SQLException;
    }

    // Seuls les DAO accèdent à la connexion, sous le même moniteur que transaction().
    Connection connexion() {
        if (!Thread.holdsLock(this)) {
            throw new IllegalStateException("Accès JDBC hors du verrou commun.");
        }
        return connexion;
    }

    public synchronized <T> T transaction(Operation<T> operation) throws SQLException {
        if (!connexion.getAutoCommit()) {
            throw new SQLException("Une transaction est déjà en cours.");
        }
        connexion.setAutoCommit(false);
        T resultat;
        try {
            resultat = operation.executer();
            connexion.commit();
        } catch (SQLException | RuntimeException | Error erreur) {
            try {
                connexion.rollback();
                connexion.setAutoCommit(true);
            } catch (SQLException e) {
                // Réactiver l'auto-commit après un rollback raté pourrait valider des écritures.
                erreur.addSuppressed(e);
                fermerApresEchec(erreur);
            }
            throw erreur;
        }
        try {
            connexion.setAutoCommit(true);
        } catch (SQLException e) {
            fermerApresEchec(e);
            throw new SQLException("Transaction validée, connexion inutilisable.", e);
        }
        return resultat;
    }

    private void fermerApresEchec(Throwable erreur) {
        try {
            connexion.close();
        } catch (SQLException e) {
            erreur.addSuppressed(e);
        }
    }

    @Override
    public synchronized void close() throws SQLException {
        connexion.close();
    }
}
