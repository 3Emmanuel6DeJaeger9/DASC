package org.example.model.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Caddy(Integer id, Integer clientId, LocalDate date, BigDecimal amount, Boolean payed) {
}
