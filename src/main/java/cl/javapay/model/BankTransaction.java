package cl.javapay.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record BankTransaction(String id, String accountId, TransactionType type, BigDecimal amount,
                              String description, LocalDateTime occurredAt) {
    public BankTransaction {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("El identificador del movimiento es obligatorio.");
        if (accountId == null || accountId.isBlank()) throw new IllegalArgumentException("La cuenta es obligatoria.");
        if (type == null) throw new IllegalArgumentException("El tipo de movimiento es obligatorio.");
        if (amount == null || amount.signum() <= 0) throw new IllegalArgumentException("El monto debe ser positivo.");
        if (description == null || description.isBlank()) throw new IllegalArgumentException("La descripción es obligatoria.");
        if (occurredAt == null) throw new IllegalArgumentException("La fecha del movimiento es obligatoria.");
    }
}