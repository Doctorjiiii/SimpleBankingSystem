package com.simplebanking;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        // An optional, read-only connection test. No SQL changes are executed.
        if (args.length > 0 && args[0].equals("--test-db")) {
            try (Connection connection = DatabaseConnection.getConnection()) {
                if (!connection.isValid(5)) {
                    throw new SQLException("The connection is not valid.");
                }
                System.out.println("Database connection successful: simple_banking_db");
            } catch (IOException | SQLException exception) {
                // Avoid printing driver messages that could contain connection details.
                System.err.println("Database connection failed. Check XAMPP, the database and local configuration.");
                System.exit(1);
            }
            return;
        }

        // Swing components should be created on Swing's event handling thread.
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                try {
                    BankingGUI window = new BankingGUI();
                    window.setVisible(true);
                } catch (IllegalArgumentException exception) {
                    javax.swing.JOptionPane.showMessageDialog(null, exception.getMessage(),
                            "Banking database unavailable", javax.swing.JOptionPane.ERROR_MESSAGE);
                }
            }
        });
    }
}
