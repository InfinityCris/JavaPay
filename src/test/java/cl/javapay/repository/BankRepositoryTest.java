package cl.javapay.repository;

import cl.javapay.dao.BankingDao;
import cl.javapay.exception.BankingException;
import cl.javapay.exception.ValidationException;
import cl.javapay.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class BankRepositoryTest {
    private final Customer customer = new Customer(
            "customer-1", "Cliente de prueba", "cliente@example.test", "+56 9 1111 1111");
    private MemoryDao dao;
    private BankRepository repository;

    @BeforeEach
    void setUp() {
        dao = new MemoryDao();
        dao.customers.put(customer.id(), customer);
        repository = new BankRepository(dao);
    }

    @Test
    void createsSavingsAccountForAnExistingCustomer() {
        BankAccount created = repository.createSavingsAccount(
                customer.id(), new BigDecimal("4.5"), BigDecimal.ZERO);

        assertInstanceOf(SavingsAccount.class, created);
        assertEquals(customer, created.getCustomer());
        assertEquals(AccountStatus.ACTIVE, created.getStatus());
        assertTrue(created.getAccountNumber().matches("JP[0-9]{12}"));
        assertEquals(BigDecimal.ZERO, created.getBalance());
        assertEquals(1, dao.accounts.size());
    }

    @Test
    void rejectsAnInterestRateAboveOneHundredPercent() {
        assertThrows(ValidationException.class, () -> repository.createSavingsAccount(
                customer.id(), new BigDecimal("100.001"), BigDecimal.ZERO));
    }

    @Test
    void depositsIncreaseBalanceAndCreateAnAuditMovement() {
        SavingsAccount account = savings("account-5", BigDecimal.ZERO);
        dao.accounts.put(account.getId(), account);

        repository.deposit(account, new BigDecimal("50000"), "Prueba");

        assertEquals(new BigDecimal("50000"), dao.accounts.get(account.getId()).getBalance());
        assertEquals(TransactionType.DEPOSIT, dao.transactions.getFirst().type());
        assertEquals(new BigDecimal("50000"), dao.transactions.getFirst().amount());
    }

    @Test
    void rejectsZeroAmountMovements() {
        SavingsAccount account = savings("account-6", BigDecimal.ZERO);
        dao.accounts.put(account.getId(), account);

        assertThrows(ValidationException.class,
                () -> repository.deposit(account, BigDecimal.ZERO, "Prueba"));
    }

    @Test
    void rejectsWithdrawalsThatWouldMakeTheBalanceNegative() {
        SavingsAccount account = savings("account-7", new BigDecimal("10000"));
        dao.accounts.put(account.getId(), account);

        assertThrows(ValidationException.class,
                () -> repository.withdraw(account, new BigDecimal("10001"), "Prueba"));
        assertTrue(dao.transactions.isEmpty());
    }

    @Test
    void rejectsWithdrawalsFromUnmaturedTermDeposits() {
        FixedTermAccount account = new FixedTermAccount(
                "account-8", "JP100000000008", customer, new BigDecimal("100000"),
                AccountStatus.ACTIVE, LocalDate.now().minusMonths(1),
                new BigDecimal("6"), 12, LocalDate.now().plusMonths(11));
        dao.accounts.put(account.getId(), account);

        assertThrows(ValidationException.class,
                () -> repository.withdraw(account, new BigDecimal("1000"), "Prueba"));
        assertTrue(dao.transactions.isEmpty());
    }

    @Test
    void creditsCalculatedInterestAsATransaction() {
        SavingsAccount account = savings("account-9", new BigDecimal("1000000"));
        dao.accounts.put(account.getId(), account);

        BigDecimal credited = repository.applyMonthlyInterest(account);

        assertEquals(new BigDecimal("3750"), credited);
        assertEquals(new BigDecimal("1003750"), dao.accounts.get(account.getId()).getBalance());
        assertEquals(TransactionType.INTEREST_CREDIT, dao.transactions.getFirst().type());
    }

    @Test
    void onlyActiveAccountsCanReceiveMovements() {
        SavingsAccount account = savings("account-10", BigDecimal.ZERO);
        dao.accounts.put(account.getId(), copy(account, account.getBalance(), AccountStatus.FROZEN));

        assertThrows(ValidationException.class,
                () -> repository.deposit(dao.accounts.get(account.getId()), BigDecimal.ONE, "Prueba"));
    }

    @Test
    void accountStateAdvancesInOrderAndCannotCloseWithBalance() {
        SavingsAccount account = savings("account-11", BigDecimal.ZERO);
        dao.accounts.put(account.getId(), account);

        BankAccount frozen = repository.advanceStatus(account);
        assertEquals(AccountStatus.FROZEN, frozen.getStatus());

        BankAccount closed = repository.advanceStatus(frozen);
        assertEquals(AccountStatus.CLOSED, closed.getStatus());
        assertThrows(ValidationException.class, () -> repository.advanceStatus(closed));
    }

    @Test
    void refusesToCloseAnAccountWithFunds() {
        SavingsAccount account = savings("account-12", new BigDecimal("1"));
        dao.accounts.put(account.getId(), copy(account, account.getBalance(), AccountStatus.FROZEN));

        assertThrows(ValidationException.class, () -> repository.advanceStatus(dao.accounts.get(account.getId())));
    }

    private SavingsAccount savings(String id, BigDecimal balance) {
        String digits = Long.toString(Math.abs((long) id.hashCode()));
        String accountNumber = "JP" + "0".repeat(12 - digits.length()) + digits;
        return new SavingsAccount(id, accountNumber,
                customer, balance, AccountStatus.ACTIVE, LocalDate.now(),
                new BigDecimal("4.5"), BigDecimal.ZERO);
    }

    private BankAccount copy(BankAccount account, BigDecimal balance, AccountStatus status) {
        if (account instanceof SavingsAccount savings) {
            return new SavingsAccount(account.getId(), account.getAccountNumber(), account.getCustomer(),
                    balance, status, account.getOpenedAt(), account.getAnnualInterestRate(),
                    savings.getMinimumInterestBalance());
        }
        FixedTermAccount term = (FixedTermAccount) account;
        return new FixedTermAccount(account.getId(), account.getAccountNumber(), account.getCustomer(),
                balance, status, account.getOpenedAt(), account.getAnnualInterestRate(),
                term.getTermMonths(), term.getMaturityDate());
    }

    private final class MemoryDao implements BankingDao {
        private final Map<String, Customer> customers = new LinkedHashMap<>();
        private final Map<String, BankAccount> accounts = new LinkedHashMap<>();
        private final List<BankTransaction> transactions = new ArrayList<>();

        @Override public void ping() { }
        @Override public List<Customer> findCustomers() { return List.copyOf(customers.values()); }
        @Override public Optional<Customer> findCustomerById(String id) { return Optional.ofNullable(customers.get(id)); }
        @Override public void insertCustomer(Customer value) { customers.put(value.id(), value); }
        @Override public void updateCustomer(Customer value) { customers.put(value.id(), value); }
        @Override public void deleteCustomer(String id) { customers.remove(id); }
        @Override public List<BankAccount> findAccounts() { return List.copyOf(accounts.values()); }
        @Override public Optional<BankAccount> findAccountById(String id) { return Optional.ofNullable(accounts.get(id)); }
        @Override public void insertAccount(BankAccount value) { accounts.put(value.getId(), value); }
        @Override public void updateAccount(BankAccount value) { accounts.put(value.getId(), value); }
        @Override public void deleteAccount(String id) { accounts.remove(id); }

        @Override
        public void updateAccountStatus(String id, String status) {
            BankAccount current = accounts.get(id);
            if (current != null) accounts.put(id, copy(current, current.getBalance(), AccountStatus.valueOf(status)));
        }

        @Override
        public List<BankTransaction> findTransactions(String accountId) {
            return transactions.stream().filter(t -> t.accountId().equals(accountId)).toList();
        }

        @Override
        public void recordTransaction(BankTransaction transaction, BigDecimal balanceDelta) {
            BankAccount current = accounts.get(transaction.accountId());
            if (current == null) throw new BankingException("No se encontró la cuenta.");
            if (transaction.type() == TransactionType.INTEREST_CREDIT) {
                YearMonth month = YearMonth.from(transaction.occurredAt());
                boolean exists = transactions.stream().anyMatch(t ->
                        t.accountId().equals(transaction.accountId())
                                && t.type() == TransactionType.INTEREST_CREDIT
                                && YearMonth.from(t.occurredAt()).equals(month));
                if (exists) throw new BankingException("Ya se abonaron intereses este mes.");
            }
            BigDecimal newBalance = current.getBalance().add(balanceDelta);
            if (newBalance.signum() < 0) throw new BankingException("Saldo insuficiente.");
            accounts.put(current.getId(), copy(current, newBalance, current.getStatus()));
            transactions.add(transaction);
        }
    }
}