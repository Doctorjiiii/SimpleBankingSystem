package com.simplebanking;

import java.math.BigDecimal;
import java.util.ArrayList;

/** Shares the customer manager and uses MySQL normally or explicit test memory mode. */
public class AccountManager {
    private ArrayList<Account> accounts = new ArrayList<>();
    private CustomerManager customerManager;
    private int nextAccountNumber = 1001;
    private boolean databaseEnabled;
    private AccountDAO accountDAO;

    public AccountManager(CustomerManager customerManager) {
        this(customerManager, customerManager != null && customerManager.isDatabaseEnabled());
    }

    // Explicit false supports isolated legacy fixtures, including customer-only JDBC tests.
    public AccountManager(CustomerManager customerManager, boolean databaseEnabled) {
        if (customerManager == null) {
            throw new IllegalArgumentException("A customer manager is required.");
        }
        if (databaseEnabled && !customerManager.isDatabaseEnabled()) {
            throw new IllegalArgumentException("Database accounts require the database customer manager.");
        }
        this.customerManager = customerManager;
        this.databaseEnabled = databaseEnabled;
        if (databaseEnabled) { accountDAO = new AccountDAO(); }
        customerManager.setAccountManager(this);
    }

    public Account createAccount(int customerId, String accountType) {
        if (customerManager.searchCustomer(customerId) == null) {
            throw new IllegalArgumentException("Customer ID does not exist. Add the customer first.");
        }
        if (!"Savings".equals(accountType) && !"Current".equals(accountType)) {
            throw new IllegalArgumentException("Choose Savings or Current as the account type.");
        }
        if (databaseEnabled) { return accountDAO.createAccount(customerId, accountType); }
        // Use a String for exact decimal money. New accounts start at zero.
        Account account = new Account(nextAccountNumber, customerId, accountType,
                new BigDecimal("0.00"), "Active");
        accounts.add(account);
        nextAccountNumber++;
        return copyAccount(account);
    }

    public boolean isDatabaseEnabled() { return databaseEnabled; }

    public ArrayList<Account> getAllAccounts() {
        if (databaseEnabled) { return accountDAO.getAllAccounts(); }
        ArrayList<Account> result = new ArrayList<>();
        for (Account account : accounts) {
            result.add(copyAccount(account));
        }
        return result;
    }

    public Account searchAccount(int accountNumber) {
        if (databaseEnabled) { return accountDAO.searchAccount(accountNumber); }
        for (Account account : accounts) {
            if (account.getAccountNumber() == accountNumber) {
                return copyAccount(account);
            }
        }
        return null;
    }

    public void changeAccountStatus(int accountNumber, String status) {
        if (!"Active".equals(status) && !"Inactive".equals(status)) {
            throw new IllegalArgumentException("Status must be Active or Inactive.");
        }
        if (databaseEnabled) { accountDAO.changeAccountStatus(accountNumber, status); return; }
        for (Account account : accounts) {
            if (account.getAccountNumber() == accountNumber) {
                account.setStatus(status);
                return;
            }
        }
        throw new IllegalArgumentException("No account found with number " + accountNumber + ".");
    }

    public boolean hasAccountsForCustomer(int customerId) {
        if (databaseEnabled) { return accountDAO.hasAccountsForCustomer(customerId); }
        for (Account account : accounts) {
            if (account.getCustomerId() == customerId) {
                return true;
            }
        }
        return false;
    }

    public int countTotalAccounts() {
        return getAllAccounts().size();
    }

    public BigDecimal calculateTotalBalances() {
        BigDecimal total = new BigDecimal("0.00");
        for (Account account : getAllAccounts()) {
            // BigDecimal.add returns a new value, so assign it back to total.
            total = total.add(account.getBalance());
        }
        return total; // Includes Active and Inactive accounts.
    }

    // Package access lets TransactionManager change the actual stored account.
    // Public searches still return copies, protecting normal callers.
    Account findStoredAccount(int accountNumber) {
        if (databaseEnabled) {
            throw new IllegalArgumentException("Database balances must be changed atomically through TransactionDAO, not through a detached Account object.");
        }
        for (Account account : accounts) {
            if (account.getAccountNumber() == accountNumber) {
                return account;
            }
        }
        throw new IllegalArgumentException("No account found with number " + accountNumber + ".");
    }

    private Account copyAccount(Account account) {
        // Copies protect the stored IDs, balances and statuses from outside edits.
        return new Account(account.getAccountNumber(), account.getCustomerId(),
                account.getAccountType(), account.getBalance(), account.getStatus());
    }
}
