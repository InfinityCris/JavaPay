package cl.javapay.ui;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

public final class Formatters {
    private static final NumberFormat CLP = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-CL"));
    private Formatters() { }

    public static String clp(BigDecimal value) {
        return CLP.format(value == null ? BigDecimal.ZERO : value);
    }
}