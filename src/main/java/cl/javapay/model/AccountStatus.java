package cl.javapay.model;

public enum AccountStatus {
    ACTIVE("Activa"),
    FROZEN("Congelada"),
    CLOSED("Cerrada");

    private final String displayName;

    AccountStatus(String displayName) { this.displayName = displayName; }
    public String displayName() { return displayName; }

    public AccountStatus next() {
        return switch (this) {
            case ACTIVE -> FROZEN;
            case FROZEN -> CLOSED;
            case CLOSED -> null;
        };
    }

    @Override public String toString() { return displayName; }
}