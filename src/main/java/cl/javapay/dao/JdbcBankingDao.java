package cl.javapay.dao;

import cl.javapay.db.ConnectionFactory;
import cl.javapay.exception.BankingException;
import cl.javapay.exception.PersistenceException;
import cl.javapay.model.*;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class JdbcBankingDao implements BankingDao {
    private static final String ACCOUNT_SELECT = """
            SELECT a.id, a.account_number, a.type, a.balance, a.status, a.opened_at,
                   c.id AS customer_id, c.full_name, c.email, c.phone,
                   COALESCE(s.annual_interest_rate, t.annual_interest_rate) AS annual_rate,
                   s.minimum_interest_balance, t.term_months, t.maturity_date
            FROM accounts a
            JOIN customers c ON c.id = a.customer_id
            LEFT JOIN savings_account_details s ON s.account_id = a.id
            LEFT JOIN term_deposit_details t ON t.account_id = a.id
            """;

    private final ConnectionFactory connections;

    public JdbcBankingDao(ConnectionFactory connections) {
        this.connections = connections;
    }

    @Override
    public void ping() {
        try (Connection connection = connections.open();
             PreparedStatement statement = connection.prepareStatement("SELECT 1");
             ResultSet ignored = statement.executeQuery()) {
            // Opening the result confirms that the configured database is reachable.
        } catch (SQLException ex) {
            throw persistence("No se pudo conectar con MySQL. Revisa la base, el usuario y las variables JAVAPAY_DB_*.", ex);
        }
    }

    @Override
    public List<Customer> findCustomers() {
        String sql = "SELECT id, full_name, email, phone FROM customers ORDER BY full_name";
        try (Connection c = connections.open(); PreparedStatement s = c.prepareStatement(sql);
             ResultSet rs = s.executeQuery()) {
            List<Customer> result = new ArrayList<>();
            while (rs.next()) result.add(mapCustomer(rs, ""));
            return result;
        } catch (SQLException ex) {
            throw persistence("No se pudieron cargar los clientes.", ex);
        }
    }

    @Override
    public Optional<Customer> findCustomerById(String id) {
        String sql = "SELECT id, full_name, email, phone FROM customers WHERE id = ?";
        try (Connection c = connections.open(); PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, id);
            try (ResultSet rs = s.executeQuery()) {
                return rs.next() ? Optional.of(mapCustomer(rs, "")) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw persistence("No se pudo buscar el cliente.", ex);
        }
    }

    @Override
    public void insertCustomer(Customer customer) {
        String sql = "INSERT INTO customers (id, full_name, email, phone) VALUES (?, ?, ?, ?)";
        try (Connection c = connections.open(); PreparedStatement s = c.prepareStatement(sql)) {
            bindCustomer(s, customer);
            s.executeUpdate();
        } catch (SQLException ex) {
            throw translateCustomerError(ex);
        }
    }

    @Override
    public void updateCustomer(Customer customer) {
        String sql = "UPDATE customers SET full_name = ?, email = ?, phone = ? WHERE id = ?";
        try (Connection c = connections.open(); PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, customer.fullName());
            s.setString(2, customer.email());
            s.setString(3, customer.phone());
            s.setString(4, customer.id());
            if (s.executeUpdate() == 0) throw new BankingException("No se encontró el cliente que quieres editar.");
        } catch (SQLException ex) {
            throw translateCustomerError(ex);
        }
    }

    @Override
    public void deleteCustomer(String id) {
        String sql = "DELETE FROM customers WHERE id = ?";
        try (Connection c = connections.open(); PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, id);
            if (s.executeUpdate() == 0) throw new BankingException("No se encontró el cliente seleccionado.");
        } catch (SQLException ex) {
            if ("23000".equals(ex.getSQLState())) {
                throw new BankingException("No se puede eliminar un cliente que todavía tiene cuentas asociadas.");
            }
            throw persistence("No se pudo eliminar el cliente.", ex);
        }
    }

    @Override
    public List<BankAccount> findAccounts() {
        String sql = ACCOUNT_SELECT + " ORDER BY a.opened_at DESC, a.account_number";
        try (Connection c = connections.open(); PreparedStatement s = c.prepareStatement(sql);
             ResultSet rs = s.executeQuery()) {
            List<BankAccount> result = new ArrayList<>();
            while (rs.next()) result.add(mapAccount(rs));
            return result;
        } catch (SQLException ex) {
            throw persistence("No se pudieron cargar las cuentas.", ex);
        }
    }

    @Override
    public Optional<BankAccount> findAccountById(String id) {
        String sql = ACCOUNT_SELECT + " WHERE a.id = ?";
        try (Connection c = connections.open(); PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, id);
            try (ResultSet rs = s.executeQuery()) {
                return rs.next() ? Optional.of(mapAccount(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw persistence("No se pudo buscar la cuenta.", ex);
        }
    }

    @Override
    public void insertAccount(BankAccount account) {
        String baseSql = "INSERT INTO accounts (id, account_number, customer_id, type, balance, status, opened_at) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection c = connections.open()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement s = c.prepareStatement(baseSql)) {
                    s.setString(1, account.getId());
                    s.setString(2, account.getAccountNumber());
                    s.setString(3, account.getCustomer().id());
                    s.setString(4, account.getType().name());
                    s.setBigDecimal(5, account.getBalance());
                    s.setString(6, account.getStatus().name());
                    s.setDate(7, Date.valueOf(account.getOpenedAt()));
                    s.executeUpdate();
                }
                insertAccountDetails(c, account);
                c.commit();
            } catch (SQLException | RuntimeException ex) {
                rollback(c);
                if (ex instanceof SQLException sqlEx) throw translateAccountError(sqlEx);
                throw ex;
            }
        } catch (SQLException ex) {
            throw persistence("No se pudo abrir la cuenta.", ex);
        }
    }

    @Override
    public void updateAccount(BankAccount account) {
        try (Connection c = connections.open()) {
            c.setAutoCommit(false);
            try {
                String baseSql = "UPDATE accounts SET customer_id = ? WHERE id = ? AND status <> 'CLOSED'";
                try (PreparedStatement s = c.prepareStatement(baseSql)) {
                    s.setString(1, account.getCustomer().id());
                    s.setString(2, account.getId());
                    if (s.executeUpdate() == 0) throw new BankingException("La cuenta no existe o ya está cerrada.");
                }
                updateAccountDetails(c, account);
                c.commit();
            } catch (SQLException | RuntimeException ex) {
                rollback(c);
                if (ex instanceof SQLException sqlEx) throw translateAccountError(sqlEx);
                throw ex;
            }
        } catch (SQLException ex) {
            throw persistence("No se pudo actualizar la cuenta.", ex);
        }
    }

    @Override
    public void deleteAccount(String id) {
        String sql = "DELETE FROM accounts WHERE id = ? AND status <> 'CLOSED'";
        try (Connection c = connections.open(); PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, id);
            if (s.executeUpdate() == 0) throw new BankingException("La cuenta no existe o ya está cerrada.");
        } catch (SQLException ex) {
            if ("23000".equals(ex.getSQLState())) {
                throw new BankingException("No se puede eliminar una cuenta que ya tiene movimientos registrados.");
            }
            throw persistence("No se pudo eliminar la cuenta.", ex);
        }
    }

    @Override
    public void updateAccountStatus(String id, String status) {
        String sql = "UPDATE accounts SET status = ? WHERE id = ? AND status <> 'CLOSED'";
        try (Connection c = connections.open(); PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, status);
            s.setString(2, id);
            if (s.executeUpdate() == 0) throw new BankingException("La cuenta ya no existe o está cerrada.");
        } catch (SQLException ex) {
            throw persistence("No se pudo cambiar el estado de la cuenta.", ex);
        }
    }

    @Override
    public List<BankTransaction> findTransactions(String accountId) {
        String sql = """
                SELECT id, account_id, type, amount, description, occurred_at
                FROM bank_transactions WHERE account_id = ?
                ORDER BY occurred_at DESC
                """;
        try (Connection c = connections.open(); PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, accountId);
            try (ResultSet rs = s.executeQuery()) {
                List<BankTransaction> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(new BankTransaction(rs.getString("id"), rs.getString("account_id"),
                            TransactionType.valueOf(rs.getString("type")), rs.getBigDecimal("amount"),
                            rs.getString("description"), rs.getTimestamp("occurred_at").toLocalDateTime()));
                }
                return result;
            }
        } catch (SQLException ex) {
            throw persistence("No se pudo cargar el historial de movimientos.", ex);
        }
    }

    @Override
    public void recordTransaction(BankTransaction transaction, BigDecimal balanceDelta) {
        try (Connection c = connections.open()) {
            c.setAutoCommit(false);
            try {
                AccountStatus status;
                AccountType type;
                BigDecimal balance;
                LocalDate maturity = null;
                String lockSql = """
                        SELECT a.status, a.type, a.balance, t.maturity_date
                        FROM accounts a
                        LEFT JOIN term_deposit_details t ON t.account_id = a.id
                        WHERE a.id = ? FOR UPDATE
                        """;
                try (PreparedStatement s = c.prepareStatement(lockSql)) {
                    s.setString(1, transaction.accountId());
                    try (ResultSet rs = s.executeQuery()) {
                        if (!rs.next()) throw new BankingException("No se encontró la cuenta.");
                        status = AccountStatus.valueOf(rs.getString("status"));
                        type = AccountType.valueOf(rs.getString("type"));
                        balance = rs.getBigDecimal("balance");
                        Date date = rs.getDate("maturity_date");
                        if (date != null) maturity = date.toLocalDate();
                    }
                }
                if (status != AccountStatus.ACTIVE) throw new BankingException("Solo se permiten movimientos en cuentas activas.");
                if (transaction.type() == TransactionType.WITHDRAWAL
                        && type == AccountType.FIXED_TERM
                        && (maturity == null || LocalDate.now().isBefore(maturity))) {
                    throw new BankingException("El depósito a plazo no permite giros antes de su vencimiento.");
                }
                if (balance.add(balanceDelta).signum() < 0) throw new BankingException("El saldo disponible no alcanza para ese giro.");
                if (transaction.type() == TransactionType.INTEREST_CREDIT && alreadyCreditedThisMonth(c, transaction)) {
                    throw new BankingException("Esta cuenta ya recibió intereses durante este mes.");
                }

                try (PreparedStatement s = c.prepareStatement("UPDATE accounts SET balance = ? WHERE id = ?")) {
                    s.setBigDecimal(1, balance.add(balanceDelta));
                    s.setString(2, transaction.accountId());
                    s.executeUpdate();
                }
                String insertSql = """
                        INSERT INTO bank_transactions (id, account_id, type, amount, description, occurred_at)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """;
                try (PreparedStatement s = c.prepareStatement(insertSql)) {
                    s.setString(1, transaction.id());
                    s.setString(2, transaction.accountId());
                    s.setString(3, transaction.type().name());
                    s.setBigDecimal(4, transaction.amount());
                    s.setString(5, transaction.description());
                    s.setTimestamp(6, Timestamp.valueOf(transaction.occurredAt()));
                    s.executeUpdate();
                }
                c.commit();
            } catch (SQLException | RuntimeException ex) {
                rollback(c);
                if (ex instanceof SQLException sqlEx) throw persistence("No se pudo guardar el movimiento bancario.", sqlEx);
                throw ex;
            }
        } catch (SQLException ex) {
            throw persistence("No se pudo completar el movimiento bancario.", ex);
        }
    }

    private boolean alreadyCreditedThisMonth(Connection c, BankTransaction transaction) throws SQLException {
        LocalDate first = transaction.occurredAt().toLocalDate().withDayOfMonth(1);
        LocalDate next = first.plusMonths(1);
        String sql = """
                SELECT COUNT(*) FROM bank_transactions
                WHERE account_id = ? AND type = 'INTEREST_CREDIT'
                  AND occurred_at >= ? AND occurred_at < ?
                """;
        try (PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, transaction.accountId());
            s.setTimestamp(2, Timestamp.valueOf(first.atStartOfDay()));
            s.setTimestamp(3, Timestamp.valueOf(next.atStartOfDay()));
            try (ResultSet rs = s.executeQuery()) {
                rs.next();
                return rs.getLong(1) > 0;
            }
        }
    }

    private void insertAccountDetails(Connection c, BankAccount account) throws SQLException {
        if (account instanceof SavingsAccount savings) {
            String sql = "INSERT INTO savings_account_details (account_id, annual_interest_rate, minimum_interest_balance) VALUES (?, ?, ?)";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                s.setString(1, account.getId());
                s.setBigDecimal(2, account.getAnnualInterestRate());
                s.setBigDecimal(3, savings.getMinimumInterestBalance());
                s.executeUpdate();
            }
        } else if (account instanceof FixedTermAccount term) {
            String sql = "INSERT INTO term_deposit_details (account_id, annual_interest_rate, term_months, maturity_date) VALUES (?, ?, ?, ?)";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                s.setString(1, account.getId());
                s.setBigDecimal(2, account.getAnnualInterestRate());
                s.setInt(3, term.getTermMonths());
                s.setDate(4, Date.valueOf(term.getMaturityDate()));
                s.executeUpdate();
            }
        }
    }

    private void updateAccountDetails(Connection c, BankAccount account) throws SQLException {
        if (account instanceof SavingsAccount savings) {
            String sql = "UPDATE savings_account_details SET annual_interest_rate = ?, minimum_interest_balance = ? WHERE account_id = ?";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                s.setBigDecimal(1, account.getAnnualInterestRate());
                s.setBigDecimal(2, savings.getMinimumInterestBalance());
                s.setString(3, account.getId());
                s.executeUpdate();
            }
        } else if (account instanceof FixedTermAccount term) {
            String sql = "UPDATE term_deposit_details SET annual_interest_rate = ?, term_months = ?, maturity_date = ? WHERE account_id = ?";
            try (PreparedStatement s = c.prepareStatement(sql)) {
                s.setBigDecimal(1, account.getAnnualInterestRate());
                s.setInt(2, term.getTermMonths());
                s.setDate(3, Date.valueOf(term.getMaturityDate()));
                s.setString(4, account.getId());
                s.executeUpdate();
            }
        }
    }

    private BankAccount mapAccount(ResultSet rs) throws SQLException {
        Customer owner = new Customer(rs.getString("customer_id"), rs.getString("full_name"),
                rs.getString("email"), rs.getString("phone"));
        String id = rs.getString("id");
        String number = rs.getString("account_number");
        BigDecimal balance = rs.getBigDecimal("balance");
        AccountStatus status = AccountStatus.valueOf(rs.getString("status"));
        LocalDate openedAt = rs.getDate("opened_at").toLocalDate();
        BigDecimal rate = rs.getBigDecimal("annual_rate");
        AccountType type = AccountType.valueOf(rs.getString("type"));
        if (type == AccountType.SAVINGS) {
            return new SavingsAccount(id, number, owner, balance, status, openedAt, rate,
                    rs.getBigDecimal("minimum_interest_balance"));
        }
        Date maturityDate = rs.getDate("maturity_date");
        return new FixedTermAccount(id, number, owner, balance, status, openedAt, rate,
                rs.getInt("term_months"), maturityDate == null ? null : maturityDate.toLocalDate());
    }

    private Customer mapCustomer(ResultSet rs, String prefix) throws SQLException {
        return new Customer(rs.getString(prefix + "id"), rs.getString(prefix + "full_name"),
                rs.getString(prefix + "email"), rs.getString(prefix + "phone"));
    }

    private void bindCustomer(PreparedStatement s, Customer customer) throws SQLException {
        s.setString(1, customer.id());
        s.setString(2, customer.fullName());
        s.setString(3, customer.email());
        s.setString(4, customer.phone());
    }

    private RuntimeException translateCustomerError(SQLException ex) {
        if ("23000".equals(ex.getSQLState())) {
            return new BankingException("Ese correo ya está registrado. Usa otro correo.");
        }
        return persistence("No se pudo guardar el cliente.", ex);
    }

    private RuntimeException translateAccountError(SQLException ex) {
        if ("23000".equals(ex.getSQLState())) {
            return new BankingException("No se pudo crear o editar la cuenta. Revisa que el cliente exista y que el número de cuenta sea único.");
        }
        return persistence("No se pudo guardar la cuenta.", ex);
    }

    private PersistenceException persistence(String message, SQLException cause) {
        return new PersistenceException(message + " Detalle: " + cause.getMessage(), cause);
    }

    private void rollback(Connection c) {
        try { c.rollback(); } catch (SQLException ignored) { }
    }
}