package org.example.model.dao;

import org.example.model.entity.Client;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public final class ClientDAO extends DAO<Client> {
    ClientDAO(ConnectDB db) {
        super(db, "clients", "SELECT t.* FROM clients t");
    }

    public List<Client> rechercherParNom(String nom, String prenom) throws SQLException {
        Filtres filtres = new Filtres();
        filtres.egal("t.last_name", nom);
        filtres.egal("t.first_name", prenom);
        return rechercher(filtres);
    }

    @Override
    Client lire(ResultSet rs) throws SQLException {
        return new Client(rs.getInt("id"), rs.getString("last_name"),
                rs.getString("first_name"), rs.getString("address"));
    }

    @Override
    public int create(Client client) throws SQLException {
        return inserer("INSERT INTO clients (last_name, first_name, address) VALUES (?, ?, ?)",
                client.lastName(), client.firstName(), client.address());
    }

    @Override
    public boolean update(Client client) throws SQLException {
        return modifier("UPDATE clients SET last_name = ?, first_name = ?, address = ? WHERE id = ?",
                client.lastName(), client.firstName(), client.address(), client.id());
    }
}
