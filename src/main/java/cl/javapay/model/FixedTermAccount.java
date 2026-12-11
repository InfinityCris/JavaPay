package cl.javapay.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class FixedTermAccount extends BankAccount {
    private final int termMonths;
    private final LocalDate maturityDate;

    public FixedTermAccount(String id, String accountNumber, Customer customer, BigDecimal balance,
                            AccountStatus status, LocalDate openedAt, BigDecimal annualInterestRate,
                            int termMonths, LocalDate maturityDate) {
        super(id, accountNumber, customer, balance, status, openedAt, annualInterestRate);
        if (termMonths < 1 || termMonths > 120) throw new IllegalArgumentException("El plazo debe estar entre 1 y 120 meses.");
        this.termMonths = termMonths;
        this.maturityDate = maturityDate == null ? openedAt.plusMonths(termMonths) : maturityDate;
    }

    @Override public AccountType getType() { return AccountType.FIXED_TERM; }

    @Override
    public BigDecimal calculateMonthlyInterest() {
        return monthlyInterestOn(getBalance());
    }

    @Override
    public BankAccount withDetails(Customer customer, BigDecimal annualRate, BigDecimal savingsMinimum, int newTermMonths) {
        return new FixedTermAccount(getId(), getAccountNumber(), customer, getBalance(), getStatus(),
                getOpenedAt(), annualRate, newTermMonths, getOpenedAt().plusMonths(newTermMonths));
    }

    public int getTermMonths() { return termMonths; }
    public LocalDate getMaturityDate() { return maturityDate; }
    public boolean isMaturedOn(LocalDate date) { return !date.isBefore(maturityDate); }
}