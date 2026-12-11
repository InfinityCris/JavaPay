package cl.javapay.model;

public enum AccountType {
    SAVINGS("Ahorro"),
    FIXED_TERM("Depósito a plazo");

    private final String displayName;

    AccountType(String displayName) { this.displayName = displayName; }
    public String displayName() { return displayName; }
    @Override public String toString() { return displayName; }
}