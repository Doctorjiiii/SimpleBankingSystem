package com.simplebanking;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.math.BigDecimal;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

/** Simple account form. All account rules are handled by AccountManager. */
public class AccountPanel extends JPanel {
    private AccountManager accountManager;
    private JTextField customerIdField = new JTextField();
    private JTextField accountNumberField = new JTextField();
    private JComboBox<String> accountTypeBox = new JComboBox<>(new String[]{"Savings", "Current"});
    private DefaultTableModel tableModel;
    private JTable accountTable;
    private JLabel totalsLabel = new JLabel();

    public AccountPanel(AccountManager accountManager) {
        this.accountManager = accountManager;
        setLayout(new BorderLayout(10, 12));
        setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));

        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.add(new JLabel("Accounts — new accounts start Active with balance 0.00."), BorderLayout.NORTH);
        JPanel form = new JPanel(new GridLayout(3, 2, 8, 8));
        form.add(new JLabel("Customer ID (for creation)"));
        form.add(customerIdField);
        form.add(new JLabel("Account type"));
        form.add(accountTypeBox);
        form.add(new JLabel("Account number (search / status)"));
        form.add(accountNumberField);
        top.add(form, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new GridLayout(2, 3, 8, 8));
        String[] actions = {"Create Account", "View Accounts", "Search Account",
                "Activate Account", "Deactivate Account", "Clear Fields"};
        for (String action : actions) {
            JButton button = new JButton(action);
            button.addActionListener(event -> handleAction(action));
            buttons.add(button);
        }
        top.add(buttons, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        tableModel = new DefaultTableModel(
                new String[]{"Account Number", "Customer ID", "Type", "Balance", "Status"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        accountTable = new JTable(tableModel);
        accountTable.setRowHeight(26);
        accountTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        accountTable.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && accountTable.getSelectedRow() >= 0) {
                int row = accountTable.getSelectedRow();
                accountNumberField.setText(tableModel.getValueAt(row, 0).toString());
                customerIdField.setText(tableModel.getValueAt(row, 1).toString());
                accountTypeBox.setSelectedItem(tableModel.getValueAt(row, 2));
            }
        });
        add(new JScrollPane(accountTable), BorderLayout.CENTER);
        add(totalsLabel, BorderLayout.SOUTH);
        refreshTable();
    }

    private void handleAction(String action) {
        try {
            if (action.equals("Create Account")) {
                int customerId = readPositiveNumber(customerIdField, "customer ID");
                Account account = accountManager.createAccount(customerId, (String) accountTypeBox.getSelectedItem());
                showSavedResult("Account created. Number: " + account.getAccountNumber());
            } else if (action.equals("View Accounts")) {
                refreshTable();
            } else if (action.equals("Search Account")) {
                int accountNumber = readPositiveNumber(accountNumberField, "account number");
                if (accountManager.searchAccount(accountNumber) == null) {
                    throw new IllegalArgumentException("No account found with this number.");
                }
                refreshTable();
                for (int row = 0; row < tableModel.getRowCount(); row++) {
                    if ((Integer) tableModel.getValueAt(row, 0) == accountNumber) {
                        accountTable.setRowSelectionInterval(row, row);
                        accountTable.scrollRectToVisible(accountTable.getCellRect(row, 0, true));
                        break;
                    }
                }
            } else if (action.equals("Activate Account") || action.equals("Deactivate Account")) {
                int accountNumber = readPositiveNumber(accountNumberField, "account number");
                String status;
                if (action.equals("Activate Account")) {
                    status = "Active";
                } else {
                    status = "Inactive";
                }
                accountManager.changeAccountStatus(accountNumber, status);
                showSavedResult("Account " + accountNumber + " is now " + status + ".");
            } else if (action.equals("Clear Fields")) {
                clearFields();
            }
        } catch (IllegalArgumentException exception) {
            showMessage(exception.getMessage(), true);
        }
    }

    private void showSavedResult(String message) {
        clearFields();
        try { refreshTable(); }
        catch (IllegalArgumentException refreshError) {
            message += "\nSaved successfully, but table refresh is unavailable. Do not repeat account creation; use View Accounts after reconnecting.";
        }
        showMessage(message, false);
    }

    // Separate the dialog so automated tests can capture messages without a modal window.
    protected void showMessage(String message, boolean error) {
        if (error) { JOptionPane.showMessageDialog(this, message, "Input error", JOptionPane.ERROR_MESSAGE); }
        else { JOptionPane.showMessageDialog(this, message); }
    }

    private int readPositiveNumber(JTextField field, String label) {
        try {
            int number = Integer.parseInt(field.getText().trim());
            if (number <= 0) {
                throw new NumberFormatException();
            }
            return number;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Enter a positive whole-number " + label + ".");
        }
    }

    public void refreshTable() {
        // Fetch before clearing: failed reads leave the previous display intact.
        java.util.ArrayList<Account> savedAccounts = accountManager.getAllAccounts();
        BigDecimal total = new BigDecimal("0.00");
        for (Account account : savedAccounts) { total = total.add(account.getBalance()); }
        tableModel.setRowCount(0);
        for (Account account : savedAccounts) {
            tableModel.addRow(new Object[]{account.getAccountNumber(), account.getCustomerId(),
                    account.getAccountType(), account.getBalance().toPlainString(), account.getStatus()});
        }
        totalsLabel.setText("Total accounts: " + savedAccounts.size()
                + "   |   Total balances: " + total.toPlainString());
    }

    private void clearFields() {
        accountTable.clearSelection();
        customerIdField.setText("");
        accountNumberField.setText("");
        accountTypeBox.setSelectedIndex(0);
        customerIdField.requestFocusInWindow();
    }
}
