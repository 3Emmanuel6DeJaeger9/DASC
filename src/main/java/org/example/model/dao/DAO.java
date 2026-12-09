package org.example.model.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public abstract class DAO<T> {
    private final ConnectDB db;
    private final String table;
    private final String selection;

    DAO(ConnectDB db, String table, String selection) {
        this.db = db;
        this.table = table;
        this.selection = selection;
    }

    public abstract int create(T entite) throws SQLException;

    public abstract boolean update(T entite) throws SQLException;

    abstract T lire(ResultSet ligne) throws SQLException;

    public final List<T> load() throws SQLException {
        return rechercher(new Filtres());
    }

    public final T getById(int id) throws SQLException {
        Filtres filtres = new Filtres();
        filtres.egal("t.id", id);
        List<T> lignes = rechercher(filtres);
        return lignes.isEmpty() ? null : lignes.getFirst();
    }

    final List<T> rechercher(Filtres filtres) throws SQLException {
        String sql = selection + filtres.conditions() + " ORDER BY t.id";
        synchronized (db) {
            try (PreparedStatement stmt = db.connexion().prepareStatement(sql)) {
                lier(stmt, filtres.parametres());
                try (ResultSet rs = stmt.executeQuery()) {
                    List<T> lignes = new ArrayList<>();
                    while (rs.next()) {
                        lignes.add(lire(rs));
                    }
                    return lignes;
                }
            }
        }
    }

    final int inserer(String sql, Object... valeurs) throws SQLException {
        synchronized (db) {
            try (PreparedStatement stmt = db.connexion().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                lier(stmt, valeurs);
                if (stmt.executeUpdate() != 1) {
                    throw new SQLException("Insertion impossible dans " + table);
                }
                try (ResultSet ids = stmt.getGeneratedKeys()) {
                    if (!ids.next()) {
                        throw new SQLException("Identifiant absent pour " + table);
                    }
                    return ids.getInt(1);
                }
            }
        }
    }

    public final boolean delete(int id) throws SQLException {
        return modifier("DELETE FROM " + table + " WHERE id = ?", id);
    }

    final boolean modifier(String sql, Object... valeurs) throws SQLException {
        synchronized (db) {
            try (PreparedStatement stmt = db.connexion().prepareStatement(sql)) {
                lier(stmt, valeurs);
                return stmt.executeUpdate() == 1;
            }
        }
    }

    private static void lier(PreparedStatement stmt, Object[] valeurs) throws SQLException {
        for (int i = 0; i < valeurs.length; i++) {
            stmt.setObject(i + 1, valeurs[i]);
        }
    }
}
