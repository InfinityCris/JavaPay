package cl.javapay.dao;

import cl.javapay.model.BankAccount;
import cl.javapay.model.BankTransaction;
import cl.javapay.model.Customer;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface BankingDao {
    void ping();
    List<Customer> findCustomers();
    Optional<Customer> findCustomerById(String id);
    void insertCustomer(Customer customer);
    void updateCustomer(Customer customer);
    void deleteCustomer(String id);
    List<BankAccount> findAccounts();
    Optional<BankAccount> findAccountById(String id);
    void insertAccount(BankAccount account);
    void updateAccount(BankAccount account);
    void deleteAccount(String id);
    void updateAccountStatus(String id, String status);
    List<BankTransaction> findTransactions(String accountId);
    void recordTransaction(BankTransaction transaction, BigDecimal balanceDelta);
}