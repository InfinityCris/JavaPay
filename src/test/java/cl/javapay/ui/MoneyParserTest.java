package cl.javapay.ui;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class MoneyParserTest {
    @Test
    void parsesChileanThousandsSeparators() {
        assertEquals(new BigDecimal("1234567"), MoneyParser.clp("1.234.567", "Monto"));
    }

    @Test
    void rejectsDecimalPesos() {
        assertThrows(IllegalArgumentException.class, () -> MoneyParser.clp("12,5", "Monto"));
    }

    @Test
    void acceptsRateWithDecimalComma() {
        assertEquals(new BigDecimal("4.5"), MoneyParser.rate("4,5"));
    }

    @Test
    void rejectsRateAboveOneHundred() {
        assertThrows(IllegalArgumentException.class, () -> MoneyParser.rate("101"));
    }
}