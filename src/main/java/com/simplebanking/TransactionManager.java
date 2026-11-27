package com.simplebanking;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;

/** Validates operations, changes shared accounts and stores successful history. */
public class TransactionManager {
    // Matches the DECIMAL(15,2) money range planned for later database integration.
    public static final BigDecimal MAX_MONEY = new BigDecimal("9999999999999.99");
    private ArrayList<Transaction> transactions = new ArrayList<>();
    private AccountManager accountManager;
    private int nextTransactionId = 1;
    private TransactionDAO transactionDAO;

    public TransactionManager(AccountManager accountManager) {
        if (accountManager == null) {
            throw new IllegalArgumentException("An account manager is required.");
        }
        this.accountManager = accountManager;
        if (accountManager.isDatabaseEnabled()) { transactionDAO = new TransactionDAO(); }
    }

    public Transaction deposit(int accountNumber, BigDecimal amount) {
        amount = validateAmount(amount);
        if (isDatabaseEnabled()) { return transactionDAO.deposit(accountNumber, amount); }
        Account account = getActiveAccount(accountNumber);
        BigDecimal newBalance = account.getBalance().add(amount);
        validateBalance(newBalance);
        Transaction transaction = createRecord("Deposit", 0, accountNumber, amount);
        account.setBalance(newBalance);
        return saveRecord(transaction);
    }

    public Transaction withdraw(int accountNumber, BigDecimal amount) {
        amount = validateAmount(amount);
        if (isDatabaseEnabled()) { return transactionDAO.withdraw(accountNumber, amount); }
        Account account = getActiveAccount(accountNumber);
        if (account.getBalance().compareTo(amount) < 0) {
            throw new IllegalArgumentException("Insufficient balance.");
        }
        BigDecimal newBalance = account.getBalance().subtract(amount);
        Transaction transaction = createRecord("Withdrawal", accountNumber, 0, amount);
        account.setBalance(newBalance);
        return saveRecord(transaction);
    }

    public Transaction transfer(int fromAccount, int toAccount, BigDecimal amount) {
        amount = validateAmount(amount);
        if (isDatabaseEnabled()) { return transactionDAO.transfer(fromAccount, toAccount, amount); }
        if (fromAccount == toAccount) {
            throw new IllegalArgumentException("Choose two different accounts for a transfer.");
        }
        Account source = getActiveAccount(fromAccount);
        Account destination = getActiveAccount(toAccount);
        if (source.getBalance().compareTo(amount) < 0) {
            throw new IllegalArgumentException("Insufficient balance in the source account.");
        }
        BigDecimal sourceBalance = source.getBalance().subtract(amount);
        BigDecimal destinationBalance = destination.getBalance().add(amount);
        validateBalance(destinationBalance);
        Transaction transaction = createRecord("Transfer", fromAccount, toAccount, amount);
        // All checks and calculations finish before either stored balance changes.
        // These simple setters cannot reject a validated value. Swing runs one event at a time.
        source.setBalance(sourceBalance);
        destination.setBalance(destinationBalance);
        return saveRecord(transaction);
    }

    public boolean isDatabaseEnabled() { return accountManager.isDatabaseEnabled(); }

    public Transaction searchTransactionById(int id) {
        if (id <= 0) { throw new IllegalArgumentException("Enter a positive transaction ID."); }
        if (isDatabaseEnabled()) { return transactionDAO.searchTransactionById(id); }
        for (Transaction record : transactions) {
            if (record.getTransactionId() == id) { return record; }
        }
        return null;
    }

    public ArrayList<Transaction> getAllTransactions() {
        if (isDatabaseEnabled()) { return transactionDAO.getAllTransactions(); }
        // A separate list protects stored history; Transaction has no setters.
        return new ArrayList<>(transactions);
    }

    public ArrayList<Transaction> getTransactionsByAccount(int accountNumber) {
        if (accountNumber <= 0) {
            throw new IllegalArgumentException("Enter a positive account number.");
        }
        if (isDatabaseEnabled()) { return transactionDAO.getTransactionsByAccount(accountNumber); }
        ArrayList<Transaction> result = new ArrayList<>();
        for (Transaction transaction : transactions) {
            if (transaction.getFromAccountNumber() == accountNumber
                    || transaction.getToAccountNumber() == accountNumber) {
                result.add(transaction);
            }
        }
        return result;
    }

    static BigDecimal validateAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero.");
        }
        if (amount.scale() > 2) {
            throw new IllegalArgumentException("Amount must have at most two decimal places.");
        }
        if (amount.compareTo(MAX_MONEY) > 0) {
            throw new IllegalArgumentException("Amount cannot exceed " + MAX_MONEY.toPlainString() + ".");
        }
        return amount.setScale(2); // Add trailing zeros without rounding valid input.
    }

    private Account getActiveAccount(int accountNumber) {
        Account account = accountManager.findStoredAccount(accountNumber);
        if (!"Active".equals(account.getStatus())) {
            throw new IllegalArgumentException("Account " + accountNumber + " is Inactive.");
        }
        return account;
    }

    static void validateBalance(BigDecimal balance) {
        if (balance.compareTo(MAX_MONEY) > 0) {
            throw new IllegalArgumentException("The resulting balance would exceed " + MAX_MONEY.toPlainString() + ".");
        }
    }

    private Transaction createRecord(String type, int from, int to, BigDecimal amount) {
        String dateTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        return new Transaction(nextTransactionId, type, from, to, amount, dateTime);
    }

    private Transaction saveRecord(Transaction transaction) {
        transactions.add(transaction);
        nextTransactionId++;
        return transaction;
    }
}
