package cl.javapay.exception;

public final class PersistenceException extends BankingException {
    public PersistenceException(String message, Throwable cause) { super(message, cause); }
}