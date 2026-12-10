package org.example.model.dao;

import org.example.model.entity.Author;
import org.example.model.entity.Book;
import org.example.model.entity.Subject;
import org.example.model.viewmodel.BookSearchVM;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public final class BookDAO extends DAO<Book> {
    BookDAO(ConnectDB db) {
        super(db, "books", """
                SELECT t.*, a.last_name, a.first_name, a.birth_date, s.name AS subject_name
                FROM books t
                LEFT JOIN authors a ON a.id = t.author_id
                LEFT JOIN subjects s ON s.id = t.subject_id
                """);
    }

    public List<Book> load(BookSearchVM criteres) throws SQLException {
        if (criteres == null) {
            return load();
        }
        Filtres filtres = new Filtres();
        filtres.egal("t.id", criteres.id());
        filtres.contient("t.title", criteres.title());
        filtres.contient("a.last_name", criteres.lastName());
        filtres.contient("a.first_name", criteres.firstName());
        filtres.contient("s.name", criteres.subjectName());
        if (criteres.maxPrice() != null) {
            filtres.ajouter("t.price <= ?", criteres.maxPrice());
        }
        return rechercher(filtres);
    }

    public boolean reserver(int bookId, int quantite) throws SQLException {
        return modifier("""
                UPDATE books SET stock_quantity = stock_quantity - ?
                WHERE id = ? AND stock_quantity >= ?
                """, quantite, bookId, quantite);
    }

    public boolean restituer(int bookId, int quantite) throws SQLException {
        return modifier("""
                UPDATE books SET stock_quantity = stock_quantity + ?
                WHERE id = ? AND stock_quantity IS NOT NULL
                """, quantite, bookId);
    }

    @Override
    Book lire(ResultSet rs) throws SQLException {
        Integer authorId = rs.getObject("author_id", Integer.class);
        Integer subjectId = rs.getObject("subject_id", Integer.class);
        Author auteur = authorId == null ? null : new Author(authorId, rs.getString("last_name"),
                rs.getString("first_name"), rs.getObject("birth_date", LocalDate.class));
        Subject sujet = subjectId == null ? null : new Subject(subjectId, rs.getString("subject_name"));
        return new Book(rs.getInt("id"), auteur, sujet, rs.getString("title"), rs.getString("isbn"),
                rs.getObject("page_count", Integer.class), rs.getObject("stock_quantity", Integer.class),
                rs.getBigDecimal("price"), rs.getObject("publish_year", Integer.class));
    }

    @Override
    public int create(Book livre) throws SQLException {
        return inserer("""
                INSERT INTO books (author_id, subject_id, title, isbn, page_count, stock_quantity, price, publish_year)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, livre.author() == null ? null : livre.author().id(),
                livre.subject() == null ? null : livre.subject().id(), livre.title(), livre.isbn(),
                livre.pageCount(), livre.stockQuantity(), livre.price(), livre.publishYear());
    }

    @Override
    public boolean update(Book livre) throws SQLException {
        return modifier("""
                UPDATE books SET author_id = ?, subject_id = ?, title = ?, isbn = ?,
                    page_count = ?, stock_quantity = ?, price = ?, publish_year = ?
                WHERE id = ?
                """, livre.author() == null ? null : livre.author().id(),
                livre.subject() == null ? null : livre.subject().id(), livre.title(), livre.isbn(),
                livre.pageCount(), livre.stockQuantity(), livre.price(), livre.publishYear(), livre.id());
    }
}
