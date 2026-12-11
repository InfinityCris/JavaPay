package cl.javapay.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class SavingsAccount extends BankAccount {
    private final BigDecimal minimumInterestBalance;

    public SavingsAccount(String id, String accountNumber, Customer customer, BigDecimal balance,
                          AccountStatus status, LocalDate openedAt, BigDecimal annualInterestRate,
                          BigDecimal minimumInterestBalance) {
        super(id, accountNumber, customer, balance, status, openedAt, annualInterestRate);
        if (minimumInterestBalance == null || minimumInterestBalance.signum() < 0) {
            throw new IllegalArgumentException("El saldo mínimo para generar interés no puede ser negativo.");
        }
        this.minimumInterestBalance = minimumInterestBalance.setScale(0);
    }

    @Override public AccountType getType() { return AccountType.SAVINGS; }

    @Override
    public BigDecimal calculateMonthlyInterest() {
        return monthlyInterestOn(getBalance().subtract(minimumInterestBalance).max(BigDecimal.ZERO));
    }

    @Override
    public BankAccount withDetails(Customer customer, BigDecimal annualRate, BigDecimal savingsMinimum, int termMonths) {
        return new SavingsAccount(getId(), getAccountNumber(), customer, getBalance(), getStatus(),
                getOpenedAt(), annualRate, savingsMinimum);
    }

    public BigDecimal getMinimumInterestBalance() { return minimumInterestBalance; }
}