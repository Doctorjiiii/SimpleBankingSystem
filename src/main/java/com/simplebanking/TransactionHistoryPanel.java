package com.simplebanking;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

/** Read-only view of the history held by the existing TransactionManager. */
public class TransactionHistoryPanel extends JPanel {
    private TransactionManager transactionManager;
    private JTextField transactionIdField = new JTextField();
    private JTextField accountNumberField = new JTextField();
    private JComboBox<String> typeBox = new JComboBox<>(
            new String[]{"All", "Deposit", "Withdrawal", "Transfer"});
    private DefaultTableModel tableModel;
    private JLabel resultLabel = new JLabel();

    public TransactionHistoryPanel(TransactionManager transactionManager) {
        this.transactionManager = transactionManager;
        setLayout(new BorderLayout(10, 12));
        setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));

        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.add(new JLabel("Transaction History — successful operations only; records are read-only."), BorderLayout.NORTH);
        JPanel form = new JPanel(new GridLayout(3, 2, 8, 8));
        form.add(new JLabel("Transaction ID (optional)"));
        form.add(transactionIdField);
        form.add(new JLabel("Account number (optional)"));
        form.add(accountNumberField);
        form.add(new JLabel("Transaction type"));
        form.add(typeBox);
        top.add(form, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new GridLayout(3, 2, 8, 8));
        String[] actions = {"View All Transactions", "Search by Transaction ID",
                "Filter by Account Number", "Filter by Transaction Type",
                "Clear Filters / Show All", "Refresh"};
        for (String action : actions) {
            JButton button = new JButton(action);
            button.addActionListener(event -> handleAction(action));
            buttons.add(button);
        }
        top.add(buttons, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        tableModel = new DefaultTableModel(new String[]{"Transaction ID", "Transaction Type",
                "From Account", "To Account", "Amount", "Date and Time"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable historyTable = new JTable(tableModel);
        historyTable.setRowHeight(26);
        historyTable.getTableHeader().setReorderingAllowed(false);
        add(new JScrollPane(historyTable), BorderLayout.CENTER);
        add(resultLabel, BorderLayout.SOUTH);
        // Names make the controls easy to identify in the plain Java smoke test.
        transactionIdField.setName("transactionId");
        accountNumberField.setName("accountNumber");
        typeBox.setName("transactionType");
        historyTable.setName("historyTable");
        resultLabel.setName("historyResult");
        refreshTable();
    }

    private void handleAction(String action) {
        try {
            if (action.equals("View All Transactions") || action.equals("Clear Filters / Show All")) {
                refreshTable();
            } else {
                if (action.equals("Search by Transaction ID") && transactionIdField.getText().trim().isEmpty()) {
                    throw new IllegalArgumentException("Enter a transaction ID to search.");
                }
                if (action.equals("Filter by Account Number") && accountNumberField.getText().trim().isEmpty()) {
                    throw new IllegalArgumentException("Enter an account number to filter.");
                }
                applyFilters();
            }
        } catch (IllegalArgumentException exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Filter error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Opening the screen or choosing Show All resets the filters and reloads records. */
    public void refreshTable() {
        transactionIdField.setText("");
        accountNumberField.setText("");
        typeBox.setSelectedItem("All");
        applyFilters();
    }

    /** Blank fields impose no restriction. Nonblank filters are combined with AND. */
    public void applyFilters() {
        int transactionId = readOptionalNumber(transactionIdField, "transaction ID");
        int accountNumber = readOptionalNumber(accountNumberField, "account number");
        String type = (String) typeBox.getSelectedItem();
        // Load before clearing so a failed SELECT preserves the previous saved display.
        java.util.ArrayList<Transaction> savedTransactions = transactionManager.getAllTransactions();
        tableModel.setRowCount(0);
        // Read the manager's latest records each time; never maintain another history list.
        for (Transaction transaction : savedTransactions) {
            boolean idMatches = transactionId == 0 || transaction.getTransactionId() == transactionId;
            boolean accountMatches = accountNumber == 0
                    || transaction.getFromAccountNumber() == accountNumber
                    || transaction.getToAccountNumber() == accountNumber;
            boolean typeMatches = "All".equals(type) || transaction.getTransactionType().equals(type);
            if (idMatches && accountMatches && typeMatches) {
                tableModel.addRow(new Object[]{transaction.getTransactionId(), transaction.getTransactionType(),
                        transaction.getFromAccountNumber(), transaction.getToAccountNumber(),
                        transaction.getAmount().setScale(2).toPlainString(), transaction.getDateTime()});
            }
        }
        if (tableModel.getRowCount() > 0) {
            resultLabel.setText("Transactions shown: " + tableModel.getRowCount());
        } else if (transactionId == 0 && accountNumber == 0 && "All".equals(type)) {
            resultLabel.setText("No successful transactions yet. Make a deposit, withdrawal or transfer first.");
        } else {
            resultLabel.setText("No matching transactions. Check the filters or choose Clear Filters / Show All.");
        }
    }

    private int readOptionalNumber(JTextField field, String label) {
        String text = field.getText().trim();
        if (text.isEmpty()) { return 0; } // Zero means this filter was left blank.
        try {
            if (!text.matches("[0-9]+")) { throw new NumberFormatException(); }
            int number = Integer.parseInt(text);
            if (number <= 0) { throw new NumberFormatException(); }
            return number;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Enter a positive whole-number " + label + ", or leave it blank.");
        }
    }
}
