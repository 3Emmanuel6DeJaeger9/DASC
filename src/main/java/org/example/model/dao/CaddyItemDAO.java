package org.example.model.dao;

import org.example.model.entity.CaddyItem;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public final class CaddyItemDAO extends DAO<CaddyItem> {
    CaddyItemDAO(ConnectDB db) {
        super(db, "caddy_items", "SELECT t.* FROM caddy_items t");
    }

    public List<CaddyItem> duPanier(int caddyId) throws SQLException {
        Filtres filtres = new Filtres();
        filtres.egal("t.caddyId", caddyId);
        return rechercher(filtres);
    }

    @Override
    CaddyItem lire(ResultSet rs) throws SQLException {
        return new CaddyItem(rs.getInt("id"), rs.getObject("caddyId", Integer.class),
                rs.getObject("bookId", Integer.class), rs.getObject("quantity", Integer.class));
    }

    @Override
    public int create(CaddyItem caddyItem) throws SQLException {
        return inserer("INSERT INTO caddy_items (caddyId, bookId, quantity) VALUES (?, ?, ?)",
                caddyItem.caddyId(), caddyItem.bookId(), caddyItem.quantity());
    }

    @Override
    public boolean update(CaddyItem caddyItem) throws SQLException {
        return modifier("UPDATE caddy_items SET caddyId = ?, bookId = ?, quantity = ? WHERE id = ?",
                caddyItem.caddyId(), caddyItem.bookId(), caddyItem.quantity(), caddyItem.id());
    }
}
