package cl.javapay.ui;

import java.math.BigDecimal;

public final class MoneyParser {
    private MoneyParser() { }

    public static BigDecimal clp(String raw, String label) {
        if (raw == null || raw.isBlank()) throw new IllegalArgumentException(label + ": ingresa un monto en pesos.");
        String normalized = raw.trim().replace(".", "").replace(" ", "");
        if (!normalized.matches("[0-9]+")) {
            throw new IllegalArgumentException(label + ": usa solo dígitos y separador de miles con punto.");
        }
        return new BigDecimal(normalized);
    }

    public static BigDecimal rate(String raw) {
        if (raw == null || raw.isBlank()) throw new IllegalArgumentException("Ingresa la tasa anual.");
        String normalized = raw.trim().replace(',', '.');
        if (!normalized.matches("[0-9]{1,3}(\\.[0-9]{1,3})?")) {
            throw new IllegalArgumentException("La tasa debe ser un porcentaje entre 0 y 100, con hasta tres decimales.");
        }
        BigDecimal value = new BigDecimal(normalized);
        if (value.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("La tasa debe estar entre 0 y 100 %.");
        }
        return value;
    }

    public static int integer(String raw, String label) {
        if (raw == null || !raw.trim().matches("[0-9]+")) throw new IllegalArgumentException(label + ": ingresa un número entero.");
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(label + ": el número está fuera de rango.");
        }
    }
}