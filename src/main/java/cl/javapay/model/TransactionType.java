package cl.javapay.model;

public enum TransactionType {
    DEPOSIT("Abono"),
    WITHDRAWAL("Giro"),
    INTEREST_CREDIT("Abono de intereses");

    private final String displayName;

    TransactionType(String displayName) { this.displayName = displayName; }
    public String displayName() { return displayName; }
}