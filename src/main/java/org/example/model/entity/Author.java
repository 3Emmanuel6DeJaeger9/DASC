package org.example.model.entity;

import java.time.LocalDate;

public record Author(Integer id, String lastName, String firstName, LocalDate birthDate) implements java.io.Serializable {
}
