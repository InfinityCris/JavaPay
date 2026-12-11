package cl.javapay.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccountInterestTest {
    private final Customer customer = new Customer(
            "customer-1", "Cliente de prueba", "cliente@example.test", "+56 9 1111 1111");

    @Test
    void savingsInterestUsesOnlyTheBalanceAboveTheMinimum() {
        SavingsAccount account = new SavingsAccount(
                "account-1", "JP100000000001", customer, new BigDecimal("1250000"),
                AccountStatus.ACTIVE, LocalDate.of(2026, 1, 1),
                new BigDecimal("4.5"), new BigDecimal("100000"));

        assertEquals(new BigDecimal("4313"), account.calculateMonthlyInterest());
    }

    @Test
    void savingsAccountDoesNotEarnBelowItsMinimumBalance() {
        SavingsAccount account = new SavingsAccount(
                "account-2", "JP100000000002", customer, new BigDecimal("90000"),
                AccountStatus.ACTIVE, LocalDate.of(2026, 1, 1),
                new BigDecimal("5"), new BigDecimal("100000"));

        assertEquals(BigDecimal.ZERO.setScale(0), account.calculateMonthlyInterest());
    }

    @Test
    void fixedTermInterestUsesTheWholeBalance() {
        FixedTermAccount account = new FixedTermAccount(
                "account-3", "JP100000000003", customer, new BigDecimal("2500000"),
                AccountStatus.ACTIVE, LocalDate.of(2026, 1, 1),
                new BigDecimal("6"), 6, LocalDate.of(2026, 7, 1));

        assertEquals(new BigDecimal("12500"), account.calculateMonthlyInterest());
    }

    @Test
    void fixedTermMaturesOnItsMaturityDate() {
        FixedTermAccount account = new FixedTermAccount(
                "account-4", "JP100000000004", customer, BigDecimal.ZERO,
                AccountStatus.ACTIVE, LocalDate.of(2026, 1, 1),
                new BigDecimal("6"), 6, LocalDate.of(2026, 7, 1));

        assertFalse(account.isMaturedOn(LocalDate.of(2026, 6, 30)));
        assertTrue(account.isMaturedOn(LocalDate.of(2026, 7, 1)));
    }
}
