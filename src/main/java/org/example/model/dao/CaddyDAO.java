package org.example.model.dao;

import org.example.model.entity.Caddy;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

public final class CaddyDAO extends DAO<Caddy> {
    CaddyDAO(ConnectDB db) {
        super(db, "caddies", "SELECT t.* FROM caddies t");
    }

    @Override
    Caddy lire(ResultSet rs) throws SQLException {
        return new Caddy(rs.getInt("id"), rs.getObject("clientId", Integer.class),
                rs.getObject("date", LocalDate.class), rs.getBigDecimal("amount"), rs.getObject("payed", Boolean.class));
    }

    @Override
    public int create(Caddy caddy) throws SQLException {
        return inserer("INSERT INTO caddies (clientId, date, amount, payed) VALUES (?, ?, ?, ?)",
                caddy.clientId(), caddy.date(), caddy.amount(), caddy.payed());
    }

    @Override
    public boolean update(Caddy caddy) throws SQLException {
        return modifier("UPDATE caddies SET clientId = ?, date = ?, amount = ?, payed = ? WHERE id = ?",
                caddy.clientId(), caddy.date(), caddy.amount(), caddy.payed(), caddy.id());
    }
}
