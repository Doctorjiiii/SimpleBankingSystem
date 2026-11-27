package com.simplebanking;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;

/** Saves balances and one history row together. No schema changes or cached balances. */
public class TransactionDAO {
    private static final String ID_LOCK = "simple_banking_db.transaction_id";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public Transaction deposit(int accountNumber, BigDecimal amount) {
        return performOperation("Deposit", 0, accountNumber, amount);
    }

    public Transaction withdraw(int accountNumber, BigDecimal amount) {
        return performOperation("Withdrawal", accountNumber, 0, amount);
    }

    public Transaction transfer(int fromAccount, int toAccount, BigDecimal amount) {
        return performOperation("Transfer", fromAccount, toAccount, amount);
    }

    private Transaction performOperation(String type, int from, int to, BigDecimal amount) {
        amount = TransactionManager.validateAmount(amount);
        if ((!type.equals("Deposit") && from <= 0) || (!type.equals("Withdrawal") && to <= 0)) {
            throw new IllegalArgumentException("Enter positive whole-number account numbers.");
        }
        if (type.equals("Transfer") && from == to) {
            throw new IllegalArgumentException("Choose two different accounts for a transfer.");
        }
        Connection connection = null;
        boolean lockHeld = false;
        boolean commitAttempted = false;
        boolean transactionEnded = false;
        try {
            connection = openConnection();
            connection.setAutoCommit(false);
            // Always take the ID lock FIRST, before ANY account-row lock.
            // Hold it until commit/rollback so another process cannot reuse our ID.
            acquireIdLock(connection);
            lockHeld = true;
            Account source = null;
            Account destination = null;
            if (type.equals("Transfer")) {
                // Every transfer locks the smaller account number first.
                if (from < to) {
                    source = lockAccount(connection, from);
                    destination = lockAccount(connection, to);
                } else {
                    destination = lockAccount(connection, to);
                    source = lockAccount(connection, from);
                }
            } else if (type.equals("Deposit")) {
                destination = lockAccount(connection, to);
            } else {
                source = lockAccount(connection, from);
            }
            BigDecimal sourceBalance = null;
            BigDecimal destinationBalance = null;
            if (source != null) {
                if (source.getBalance().compareTo(amount) < 0) {
                    throw new IllegalArgumentException("Insufficient balance.");
                }
                sourceBalance = source.getBalance().subtract(amount);
            }
            if (destination != null) {
                destinationBalance = destination.getBalance().add(amount);
                TransactionManager.validateBalance(destinationBalance);
            }
            int id = nextTransactionId(connection);
            Transaction record = new Transaction(id, type, from, to, amount, LocalDateTime.now().format(DATE_FORMAT));
            // All validation is complete. Both writes and history share this connection.
            if (source != null) { updateBalance(connection, from, sourceBalance); }
            if (destination != null) { updateBalance(connection, to, destinationBalance); }
            insertTransaction(connection, record);
            commitAttempted = true;
            commitTransaction(connection);
            transactionEnded = true;
            return record; // A receipt is returned only after commit returns successfully.
        } catch (SQLException exception) {
            transactionEnded = rollback(connection);
            if (commitAttempted || !transactionEnded) { throw uncertainOutcome(); }
            throw writeError(exception);
        } catch (IllegalArgumentException exception) {
            transactionEnded = rollback(connection);
            if (commitAttempted || !transactionEnded) { throw uncertainOutcome(); }
            throw exception;
        } catch (RuntimeException exception) {
            transactionEnded = rollback(connection);
            if (commitAttempted || !transactionEnded) { throw uncertainOutcome(); }
            throw new IllegalArgumentException("An unexpected transaction error occurred. The operation was rolled back.");
        } catch (IOException exception) {
            throw new IllegalArgumentException("Transaction configuration could not be loaded. No money operation was started.");
        } finally {
            // Never release the named lock while an unresolved transaction is left open.
            if (lockHeld && transactionEnded) { releaseIdLock(connection); }
            if (connection != null) {
                try { connection.close(); }
                catch (SQLException ignored) {
                    // A close error must not turn a confirmed commit into a reported failure.
                }
            }
        }
    }

    protected Connection openConnection() throws IOException, SQLException {
        return DatabaseConnection.getConnection();
    }

    private void acquireIdLock(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT GET_LOCK(?, 5)")) {
            statement.setString(1, ID_LOCK);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next() || rows.getInt(1) != 1) {
                    throw new SQLException("Transaction ID lock unavailable.", "HY000", 1205);
                }
            }
        }
    }

    private Account lockAccount(Connection connection, int number) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT account_number, customer_id, account_type, balance, status FROM accounts WHERE account_number = ? FOR UPDATE")) {
            statement.setInt(1, number);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) { throw new IllegalArgumentException("No account found with number " + number + "."); }
                if (!"Active".equals(rows.getString("status"))) {
                    throw new IllegalArgumentException("Account " + number + " is Inactive.");
                }
                return new Account(number, rows.getInt("customer_id"), rows.getString("account_type"),
                        rows.getBigDecimal("balance"), rows.getString("status"));
            }
        }
    }

    private int nextTransactionId(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT COALESCE(MAX(transaction_id), 0) FROM transactions");
             ResultSet rows = statement.executeQuery()) {
            rows.next();
            long maximum = rows.getLong(1);
            if (maximum >= Integer.MAX_VALUE) { throw new IllegalArgumentException("No more transaction IDs are available."); }
            return (int) maximum + 1;
        }
    }

    private void updateBalance(Connection connection, int number, BigDecimal balance) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("UPDATE accounts SET balance = ? WHERE account_number = ?")) {
            statement.setBigDecimal(1, balance); statement.setInt(2, number);
            if (statement.executeUpdate() != 1) { throw new SQLException("Account update did not affect one row."); }
        }
        afterBalanceUpdate(connection, number);
    }

    // Small protected methods let tests force failures on their OWN isolated accounts.
    // Normal application code never enables a test flag or changes this behavior.
    protected void afterBalanceUpdate(Connection connection, int accountNumber) throws SQLException { }

    protected void insertTransaction(Connection connection, Transaction record) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO transactions (transaction_id, transaction_type, from_account_number, to_account_number, amount, date_time) VALUES (?, ?, ?, ?, ?, ?)")) {
            statement.setInt(1, record.getTransactionId());
            statement.setString(2, record.getTransactionType());
            if (record.getFromAccountNumber() == 0) { statement.setNull(3, Types.INTEGER); }
            else { statement.setInt(3, record.getFromAccountNumber()); }
            if (record.getToAccountNumber() == 0) { statement.setNull(4, Types.INTEGER); }
            else { statement.setInt(4, record.getToAccountNumber()); }
            statement.setBigDecimal(5, record.getAmount());
            statement.setTimestamp(6, Timestamp.valueOf(record.getDateTime()));
            if (statement.executeUpdate() != 1) { throw new SQLException("History insert did not affect one row."); }
        }
    }

    protected void commitTransaction(Connection connection) throws SQLException { connection.commit(); }

    private boolean rollback(Connection connection) {
        if (connection == null) { return true; }
        try { connection.rollback(); return true; }
        catch (SQLException exception) { return false; }
    }

    private void releaseIdLock(Connection connection) {
        try (PreparedStatement statement = connection.prepareStatement("SELECT RELEASE_LOCK(?)")) {
            statement.setString(1, ID_LOCK);
            statement.executeQuery().close();
        } catch (SQLException ignored) { /* Connection close is also a lock-release safeguard. */ }
    }

    private IllegalArgumentException uncertainOutcome() {
        return new IllegalArgumentException("Transaction outcome is uncertain. Check saved balances and transaction history before retrying. Do not repeat the operation until checked.");
    }

    private IllegalArgumentException writeError(SQLException exception) {
        int code = exception.getErrorCode();
        if (code == 1205 || code == 1213) {
            return new IllegalArgumentException("Transaction could not obtain a database lock. It was not committed; refresh before trying again.");
        }
        if (code == 1062) {
            return new IllegalArgumentException("Duplicate transaction ID. The money operation was rolled back; refresh before trying again.");
        }
        return new IllegalArgumentException("Transaction database operation was not committed. Check MySQL and permissions, then refresh. SQL error code: " + code);
    }

    public ArrayList<Transaction> getAllTransactions() {
        return readTransactions("SELECT transaction_id, transaction_type, from_account_number, to_account_number, amount, date_time FROM transactions ORDER BY transaction_id", 0, false);
    }

    public Transaction searchTransactionById(int id) {
        if (id <= 0) { throw new IllegalArgumentException("Enter a positive transaction ID."); }
        ArrayList<Transaction> records = readTransactions("SELECT transaction_id, transaction_type, from_account_number, to_account_number, amount, date_time FROM transactions WHERE transaction_id = ? ORDER BY transaction_id", id, false);
        if (records.isEmpty()) { return null; }
        return records.get(0);
    }

    public ArrayList<Transaction> getTransactionsByAccount(int number) {
        if (number <= 0) { throw new IllegalArgumentException("Enter a positive account number."); }
        return readTransactions("SELECT transaction_id, transaction_type, from_account_number, to_account_number, amount, date_time FROM transactions WHERE from_account_number = ? OR to_account_number = ? ORDER BY transaction_id", number, true);
    }

    private ArrayList<Transaction> readTransactions(String sql, int number, boolean bothAccounts) {
        ArrayList<Transaction> records = new ArrayList<>();
        try (Connection connection = openConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            // All SQL strings above are fixed; only numeric values are bound here.
            if (number > 0) { statement.setInt(1, number); }
            if (bothAccounts) { statement.setInt(2, number); }
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    // JDBC getInt returns 0 for SQL NULL: the Java external-account marker.
                    records.add(new Transaction(rows.getInt("transaction_id"), rows.getString("transaction_type"),
                            rows.getInt("from_account_number"), rows.getInt("to_account_number"),
                            rows.getBigDecimal("amount"), rows.getTimestamp("date_time").toLocalDateTime().format(DATE_FORMAT)));
                }
            }
            return records;
        } catch (IOException | SQLException exception) {
            throw new IllegalArgumentException("Transaction history could not be loaded. Check MySQL, configuration and permissions.");
        }
    }
}
