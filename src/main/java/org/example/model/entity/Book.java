package org.example.model.entity;

import java.math.BigDecimal;

public record Book(Integer id, Author author, Subject subject, String title, String isbn,
                   Integer pageCount, Integer stockQuantity, BigDecimal price, Integer publishYear) implements java.io.Serializable {
}
