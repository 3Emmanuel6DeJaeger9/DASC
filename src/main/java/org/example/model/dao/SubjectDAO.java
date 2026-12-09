package org.example.model.dao;

import org.example.model.entity.Subject;
import org.example.model.viewmodel.SubjectSearchVM;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public final class SubjectDAO extends DAO<Subject> {
    SubjectDAO(ConnectDB db) {
        super(db, "subjects", "SELECT t.* FROM subjects t");
    }

    public List<Subject> load(SubjectSearchVM criteres) throws SQLException {
        if (criteres == null) {
            return load();
        }
        Filtres filtres = new Filtres();
        filtres.egal("t.id", criteres.id());
        filtres.egal("t.name", criteres.name());
        return rechercher(filtres);
    }

    @Override
    Subject lire(ResultSet rs) throws SQLException {
        return new Subject(rs.getInt("id"), rs.getString("name"));
    }

    @Override
    public int create(Subject subject) throws SQLException {
        return inserer("INSERT INTO subjects (name) VALUES (?)",
                subject.name());
    }

    @Override
    public boolean update(Subject subject) throws SQLException {
        return modifier("UPDATE subjects SET name = ? WHERE id = ?",
                subject.name(), subject.id());
    }
}
