package com.simplebanking;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;

/** Only customer SQL belongs here. No schema, account or transaction writes. */
public class CustomerDAO {
    public ArrayList<Customer> getAllCustomers() {
        ArrayList<Customer> result = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT customer_id, name, email, phone FROM customers ORDER BY customer_id");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) { result.add(readCustomer(rows)); }
            return result;
        } catch (IOException | SQLException exception) { throw databaseError(exception); }
    }

    public Customer searchCustomer(int id) {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT customer_id, name, email, phone FROM customers WHERE customer_id = ?")) {
            statement.setInt(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                if (rows.next()) { return readCustomer(rows); }
                return null;
            }
        } catch (IOException | SQLException exception) { throw databaseError(exception); }
    }

    public Customer addCustomer(String name, String email, String phone) {
        try (Connection connection = DatabaseConnection.getConnection()) {
            // All app instances use the SAME lock before reading MAX and inserting.
            // Unlike a Java synchronized method, this coordinates separate processes.
            try (PreparedStatement lock = connection.prepareStatement("SELECT GET_LOCK(?, 5)")) {
                lock.setString(1, "simple_banking_db.customer_id");
                try (ResultSet result = lock.executeQuery()) {
                    if (!result.next() || result.getInt(1) != 1) {
                        throw new SQLException("Customer ID lock unavailable.");
                    }
                }
            }
            try {
                int id;
                try (PreparedStatement maximum = connection.prepareStatement(
                        "SELECT COALESCE(MAX(customer_id), 0) FROM customers");
                     ResultSet result = maximum.executeQuery()) {
                    result.next();
                    long highest = result.getLong(1);
                    if (highest >= Integer.MAX_VALUE) {
                        throw new IllegalArgumentException("No more customer IDs are available.");
                    }
                    id = (int) highest + 1;
                }
                try (PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO customers (customer_id, name, email, phone) VALUES (?, ?, ?, ?)")) {
                    insert.setInt(1, id); insert.setString(2, name);
                    insert.setString(3, email); insert.setString(4, phone);
                    insert.executeUpdate();
                }
                // Auto-commit completed before the saved Customer is returned.
                return new Customer(id, name, email, phone);
            } finally {
                try (PreparedStatement unlock = connection.prepareStatement("SELECT RELEASE_LOCK(?)")) {
                    unlock.setString(1, "simple_banking_db.customer_id");
                    unlock.executeQuery().close();
                } catch (SQLException ignored) {
                    // Closing this connection also releases its named lock.
                    // Do not label a committed INSERT as failed because unlock failed.
                }
            }
        } catch (IOException | SQLException exception) { throw databaseError(exception); }
    }

    public void updateCustomer(int id, String name, String email, String phone) {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE customers SET name = ?, email = ?, phone = ? WHERE customer_id = ?")) {
            statement.setString(1, name); statement.setString(2, email);
            statement.setString(3, phone); statement.setInt(4, id);
            if (statement.executeUpdate() == 0 && searchCustomer(id) == null) {
                throw new IllegalArgumentException("No customer found with ID " + id + ".");
            }
        } catch (IOException | SQLException exception) { throw databaseError(exception); }
    }

    public void deleteCustomer(int id) {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM customers WHERE customer_id = ?")) {
            statement.setInt(1, id);
            if (statement.executeUpdate() == 0) {
                throw new IllegalArgumentException("No customer found with ID " + id + ".");
            }
        } catch (IOException | SQLException exception) { throw databaseError(exception); }
    }

    private Customer readCustomer(ResultSet rows) throws SQLException {
        return new Customer(rows.getInt("customer_id"), rows.getString("name"),
                rows.getString("email"), rows.getString("phone"));
    }

    private IllegalArgumentException databaseError(Exception exception) {
        if (exception instanceof SQLException) {
            int code = ((SQLException) exception).getErrorCode();
            if (code == 1062) {
                return new IllegalArgumentException("Email or customer ID already exists. Refresh and try again.");
            }
            if (code == 1451) {
                return new IllegalArgumentException("This customer has database accounts and cannot be deleted.");
            }
        }
        // Never include raw driver messages, URLs with options, or credentials.
        return new IllegalArgumentException("Customer database operation failed. Check MySQL, configuration and permissions; refresh to verify saved data.");
    }
}
