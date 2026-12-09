package org.example.model.dao;

import org.example.model.entity.Author;
import org.example.model.viewmodel.AuthorSearchVM;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public final class AuthorDAO extends DAO<Author> {
    AuthorDAO(ConnectDB db) {
        super(db, "authors", "SELECT t.* FROM authors t");
    }

    public List<Author> load(AuthorSearchVM criteres) throws SQLException {
        if (criteres == null) {
            return load();
        }
        Filtres filtres = new Filtres();
        filtres.egal("t.id", criteres.id());
        filtres.contient("t.last_name", criteres.lastName());
        filtres.contient("t.first_name", criteres.firstName());
        return rechercher(filtres);
    }

    @Override
    Author lire(ResultSet rs) throws SQLException {
        return new Author(rs.getInt("id"), rs.getString("last_name"),
                rs.getString("first_name"), rs.getObject("birth_date", LocalDate.class));
    }

    @Override
    public int create(Author author) throws SQLException {
        return inserer("INSERT INTO authors (last_name, first_name, birth_date) VALUES (?, ?, ?)",
                author.lastName(), author.firstName(), author.birthDate());
    }

    @Override
    public boolean update(Author author) throws SQLException {
        return modifier("UPDATE authors SET last_name = ?, first_name = ?, birth_date = ? WHERE id = ?",
                author.lastName(), author.firstName(), author.birthDate(), author.id());
    }
}
