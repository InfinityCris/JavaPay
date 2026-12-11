package cl.javapay.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;

public abstract class BankAccount implements InterestBearing {
    private final String id;
    private final String accountNumber;
    private final Customer customer;
    private final BigDecimal balance;
    private final AccountStatus status;
    private final LocalDate openedAt;
    private final BigDecimal annualInterestRate;

    protected BankAccount(String id, String accountNumber, Customer customer, BigDecimal balance,
                          AccountStatus status, LocalDate openedAt, BigDecimal annualInterestRate) {
        this.id = requireText(id, "El identificador de cuenta es obligatorio.");
        this.accountNumber = requireText(accountNumber, "El número de cuenta es obligatorio.");
        this.customer = Objects.requireNonNull(customer, "El cliente es obligatorio.");
        this.balance = Objects.requireNonNull(balance, "El saldo es obligatorio.").setScale(0, RoundingMode.HALF_UP);
        this.status = Objects.requireNonNull(status, "El estado es obligatorio.");
        this.openedAt = Objects.requireNonNull(openedAt, "La fecha de apertura es obligatoria.");
        this.annualInterestRate = Objects.requireNonNull(annualInterestRate, "La tasa es obligatoria.");
        if (this.balance.signum() < 0) throw new IllegalArgumentException("El saldo no puede ser negativo.");
        if (annualInterestRate.signum() < 0 || annualInterestRate.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("La tasa anual debe estar entre 0 y 100 %.");
        }
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(message);
        return value.trim();
    }

    protected BigDecimal monthlyInterestOn(BigDecimal eligibleBalance) {
        if (eligibleBalance.signum() <= 0 || annualInterestRate.signum() == 0) return BigDecimal.ZERO.setScale(0);
        return eligibleBalance.multiply(annualInterestRate)
                .divide(new BigDecimal("1200"), 0, RoundingMode.HALF_UP);
    }

    public abstract AccountType getType();
    public abstract BankAccount withDetails(Customer customer, BigDecimal annualRate,
                                            BigDecimal savingsMinimum, int termMonths);

    public String getId() { return id; }
    public String getAccountNumber() { return accountNumber; }
    public Customer getCustomer() { return customer; }
    public BigDecimal getBalance() { return balance; }
    public AccountStatus getStatus() { return status; }
    public LocalDate getOpenedAt() { return openedAt; }
    public BigDecimal getAnnualInterestRate() { return annualInterestRate; }
    public boolean isEditable() { return status != AccountStatus.CLOSED; }
}