package cl.javapay.repository;

import cl.javapay.dao.BankingDao;
import cl.javapay.exception.BankingException;
import cl.javapay.exception.ValidationException;
import cl.javapay.model.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

public final class BankRepository {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern PHONE = Pattern.compile("^[+0-9() .-]{6,25}$");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final BankingDao dao;

    public BankRepository(BankingDao dao) {
        this.dao = dao;
    }

    public void ping() { dao.ping(); }
    public List<Customer> getCustomers() { return dao.findCustomers(); }
    public List<BankAccount> getAccounts() { return dao.findAccounts(); }
    public List<BankTransaction> getTransactions(String accountId) { return dao.findTransactions(accountId); }

    public Customer createCustomer(String name, String email, String phone) {
        validateCustomer(name, email, phone);
        Customer customer = new Customer(UUID.randomUUID().toString(), name.trim(), email.trim(), phone.trim());
        dao.insertCustomer(customer);
        return customer;
    }

    public Customer updateCustomer(String id, String name, String email, String phone) {
        validateCustomer(name, email, phone);
        Customer customer = new Customer(id, name.trim(), email.trim(), phone.trim());
        dao.updateCustomer(customer);
        return customer;
    }

    public void deleteCustomer(Customer customer) {
        dao.deleteCustomer(customer.id());
    }

    public BankAccount createSavingsAccount(String customerId, BigDecimal annualRate, BigDecimal minimumBalance) {
        Customer customer = requireCustomer(customerId);
        validateRate(annualRate);
        validateMoney(minimumBalance, "El saldo mínimo");
        BankAccount account = new SavingsAccount(UUID.randomUUID().toString(), newAccountNumber(), customer,
                BigDecimal.ZERO, AccountStatus.ACTIVE, LocalDate.now(), annualRate, minimumBalance);
        dao.insertAccount(account);
        return account;
    }

    public BankAccount createFixedTermAccount(String customerId, BigDecimal annualRate, int termMonths) {
        Customer customer = requireCustomer(customerId);
        validateRate(annualRate);
        validateTerm(termMonths);
        LocalDate opened = LocalDate.now();
        BankAccount account = new FixedTermAccount(UUID.randomUUID().toString(), newAccountNumber(), customer,
                BigDecimal.ZERO, AccountStatus.ACTIVE, opened, annualRate, termMonths,
                opened.plusMonths(termMonths));
        dao.insertAccount(account);
        return account;
    }

    public BankAccount updateAccount(BankAccount current, String customerId, BigDecimal annualRate,
                                     BigDecimal minimumBalance, int termMonths) {
        if (!current.isEditable()) throw new ValidationException("Una cuenta cerrada no se puede editar.");
        validateRate(annualRate);
        if (current.getType() == AccountType.SAVINGS) validateMoney(minimumBalance, "El saldo mínimo");
        if (current.getType() == AccountType.FIXED_TERM) validateTerm(termMonths);
        BankAccount updated = current.withDetails(requireCustomer(customerId), annualRate, minimumBalance, termMonths);
        dao.updateAccount(updated);
        return updated;
    }

    public void deleteAccount(BankAccount account) {
        if (account.getStatus() == AccountStatus.CLOSED) throw new ValidationException("Una cuenta cerrada no se puede eliminar.");
        dao.deleteAccount(account.getId());
    }

    public BankAccount advanceStatus(BankAccount account) {
        AccountStatus next = account.getStatus().next();
        if (next == null) throw new ValidationException("La cuenta ya está cerrada.");
        if (next == AccountStatus.CLOSED && account.getBalance().signum() > 0) {
            throw new ValidationException("Para cerrar la cuenta, primero debe quedar con saldo cero.");
        }
        dao.updateAccountStatus(account.getId(), next.name());
        return dao.findAccountById(account.getId())
                .orElseThrow(() -> new BankingException("No se encontró la cuenta actualizada."));
    }

    public void deposit(BankAccount account, BigDecimal amount, String description) {
        postMovement(account, TransactionType.DEPOSIT, amount, description, amount);
    }

    public void withdraw(BankAccount account, BigDecimal amount, String description) {
        postMovement(account, TransactionType.WITHDRAWAL, amount, description, amount.negate());
    }

    public BigDecimal applyMonthlyInterest(BankAccount account) {
        if (account.getStatus() != AccountStatus.ACTIVE) throw new ValidationException("Solo las cuentas activas reciben intereses.");
        BigDecimal amount = account.calculateMonthlyInterest();
        if (amount.signum() <= 0) throw new ValidationException("El interés calculado es menor a un peso. No se registró un abono.");
        postMovement(account, TransactionType.INTEREST_CREDIT, amount,
                "Abono de intereses del mes", amount);
        return amount;
    }

    private void postMovement(BankAccount account, TransactionType type, BigDecimal amount,
                              String description, BigDecimal balanceDelta) {
        if (account.getStatus() != AccountStatus.ACTIVE) throw new ValidationException("Solo las cuentas activas permiten movimientos.");
        validateMoney(amount, "El monto");
        if (amount == null || amount.signum() <= 0) throw new ValidationException("El monto debe ser mayor que cero.");
        if (description == null || description.isBlank()) throw new ValidationException("La descripción del movimiento es obligatoria.");
        String cleanDescription = description.trim();
        if (cleanDescription.length() > 200) throw new ValidationException("La descripción no puede superar 200 caracteres.");
        if (type == TransactionType.WITHDRAWAL && account instanceof FixedTermAccount term
                && !term.isMaturedOn(LocalDate.now())) {
            throw new ValidationException("El depósito a plazo no permite giros antes de su vencimiento.");
        }
        if (type == TransactionType.WITHDRAWAL && account.getBalance().compareTo(amount) < 0) {
            throw new ValidationException("El saldo disponible no alcanza para ese giro.");
        }
        BankTransaction transaction = new BankTransaction(UUID.randomUUID().toString(), account.getId(),
                type, amount.setScale(0, RoundingMode.UNNECESSARY), cleanDescription, LocalDateTime.now());
        dao.recordTransaction(transaction, balanceDelta.setScale(0, RoundingMode.UNNECESSARY));
    }

    private Customer requireCustomer(String id) {
        if (id == null || id.isBlank()) throw new ValidationException("Selecciona un cliente.");
        return dao.findCustomerById(id).orElseThrow(() -> new ValidationException("El cliente seleccionado ya no existe."));
    }

    private void validateCustomer(String name, String email, String phone) {
        if (name == null || name.isBlank() || name.trim().length() < 2 || name.trim().length() > 100) {
            throw new ValidationException("El nombre debe tener entre 2 y 100 caracteres.");
        }
        if (email == null || !EMAIL.matcher(email.trim()).matches() || email.trim().length() > 150) {
            throw new ValidationException("Ingresa un correo válido de hasta 150 caracteres.");
        }
        if (phone == null || !PHONE.matcher(phone.trim()).matches()) {
            throw new ValidationException("El teléfono debe tener entre 6 y 25 caracteres numéricos y puede incluir +, espacios, paréntesis o guiones.");
        }
    }

    private void validateRate(BigDecimal rate) {
        if (rate == null || rate.signum() < 0 || rate.compareTo(new BigDecimal("100")) > 0) {
            throw new ValidationException("La tasa anual debe estar entre 0 y 100 %.");
        }
        if (rate.scale() > 3) throw new ValidationException("La tasa admite hasta tres decimales.");
    }

    private void validateMoney(BigDecimal amount, String label) {
        if (amount == null || amount.signum() < 0) throw new ValidationException(label + " no puede ser negativo.");
        try {
            amount.setScale(0, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw new ValidationException(label + " debe expresarse en pesos enteros.");
        }
    }

    private void validateTerm(int termMonths) {
        if (termMonths < 1 || termMonths > 120) throw new ValidationException("El plazo debe estar entre 1 y 120 meses.");
    }

    private String newAccountNumber() {
        StringBuilder digits = new StringBuilder("JP");
        for (int i = 0; i < 12; i++) digits.append(RANDOM.nextInt(10));
        return digits.toString();
    }
}