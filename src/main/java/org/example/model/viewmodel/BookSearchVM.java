package org.example.model.viewmodel;

import java.math.BigDecimal;

public record BookSearchVM(Integer id, String title, String lastName, String firstName,
                           String subjectName, BigDecimal maxPrice) implements java.io.Serializable {
}
