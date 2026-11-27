package com.simplebanking;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;

/** Account creation, reads and status changes only. No balance or transaction writes. */
public class AccountDAO {
    public Account createAccount(int customerId, String accountType) {
        if (customerId <= 0) { throw new IllegalArgumentException("Enter a positive customer ID."); }
        if (!"Savings".equals(accountType) && !"Current".equals(accountType)) {
            throw new IllegalArgumentException("Choose Savings or Current as the account type.");
        }
        try (Connection connection = DatabaseConnection.getConnection()) {
            // One server lock coordinates account-number allocation across app instances.
            try (PreparedStatement lock = connection.prepareStatement("SELECT GET_LOCK(?, 5)")) {
                lock.setString(1, "simple_banking_db.account_number");
                try (ResultSet rows = lock.executeQuery()) {
                    if (!rows.next() || rows.getInt(1) != 1) {
                        throw new SQLException("Account-number lock unavailable.");
                    }
                }
            }
            try {
                int number;
                try (PreparedStatement maximum = connection.prepareStatement(
                        "SELECT COALESCE(MAX(account_number), 1000) FROM accounts");
                     ResultSet rows = maximum.executeQuery()) {
                    rows.next();
                    long highest = rows.getLong(1);
                    if (highest < 1000) { highest = 1000; }
                    if (highest >= Integer.MAX_VALUE) {
                        throw new IllegalArgumentException("No more account numbers are available.");
                    }
                    number = (int) highest + 1;
                }
                BigDecimal balance = new BigDecimal("0.00");
                try (PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO accounts (account_number, customer_id, account_type, balance, status) VALUES (?, ?, ?, ?, ?)")) {
                    insert.setInt(1, number); insert.setInt(2, customerId);
                    insert.setString(3, accountType); insert.setBigDecimal(4, balance);
                    insert.setString(5, "Active");
                    insert.executeUpdate();
                }
                // The INSERT auto-commits before releasing the lock on this connection.
                return new Account(number, customerId, accountType, balance, "Active");
            } finally {
                try (PreparedStatement unlock = connection.prepareStatement("SELECT RELEASE_LOCK(?)")) {
                    unlock.setString(1, "simple_banking_db.account_number");
                    unlock.executeQuery().close();
                } catch (SQLException ignored) {
                    // Connection close releases the lock too; do not misreport a saved INSERT.
                }
            }
        } catch (IOException | SQLException exception) { throw databaseError(exception); }
    }

    public ArrayList<Account> getAllAccounts() {
        ArrayList<Account> accounts = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT account_number, customer_id, account_type, balance, status FROM accounts ORDER BY account_number");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) { accounts.add(readAccount(rows)); }
            return accounts;
        } catch (IOException | SQLException exception) { throw databaseError(exception); }
    }

    public Account searchAccount(int number) {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT account_number, customer_id, account_type, balance, status FROM accounts WHERE account_number = ?")) {
            statement.setInt(1, number);
            try (ResultSet rows = statement.executeQuery()) {
                if (rows.next()) { return readAccount(rows); }
                return null;
            }
        } catch (IOException | SQLException exception) { throw databaseError(exception); }
    }

    public void changeAccountStatus(int number, String status) {
        if (!"Active".equals(status) && !"Inactive".equals(status)) {
            throw new IllegalArgumentException("Status must be Active or Inactive.");
        }
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE accounts SET status = ? WHERE account_number = ?")) {
            statement.setString(1, status); statement.setInt(2, number);
            if (statement.executeUpdate() == 0 && searchAccount(number) == null) {
                throw new IllegalArgumentException("No account found with number " + number + ".");
            }
        } catch (IOException | SQLException exception) { throw databaseError(exception); }
    }

    public boolean hasAccountsForCustomer(int customerId) {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT account_number FROM accounts WHERE customer_id = ? LIMIT 1")) {
            statement.setInt(1, customerId);
            try (ResultSet rows = statement.executeQuery()) { return rows.next(); }
        } catch (IOException | SQLException exception) { throw databaseError(exception); }
    }

    private Account readAccount(ResultSet rows) throws SQLException {
        return new Account(rows.getInt("account_number"), rows.getInt("customer_id"),
                rows.getString("account_type"), rows.getBigDecimal("balance"), rows.getString("status"));
    }

    private IllegalArgumentException databaseError(Exception exception) {
        if (exception instanceof SQLException) {
            int code = ((SQLException) exception).getErrorCode();
            if (code == 1062) {
                return new IllegalArgumentException("Account number already exists. Refresh and try again.");
            }
            if (code == 1452) {
                return new IllegalArgumentException("Customer ID does not exist. Add the customer first.");
            }
        }
        return new IllegalArgumentException("Account database operation failed. Check MySQL, configuration and permissions; refresh to verify saved data.");
    }
}
