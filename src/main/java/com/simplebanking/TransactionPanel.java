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
import javax.swing.table.DefaultTableModel;

/** Money form plus a receipt for the most recent successful operation. */
public class TransactionPanel extends JPanel {
    private TransactionManager transactionManager;
    private AccountManager accountManager;
    private JComboBox<String> operationBox = new JComboBox<>(new String[]{"Deposit", "Withdrawal", "Transfer"});
    private JTextField fromField = new JTextField();
    private JTextField toField = new JTextField();
    private JTextField amountField = new JTextField();
    private JButton submitButton = new JButton("Deposit Money");
    private DefaultTableModel receiptModel;

    public TransactionPanel(TransactionManager transactionManager, AccountManager accountManager) {
        this.transactionManager = transactionManager;
        this.accountManager = accountManager;
        fromField.setName("fromAccount"); toField.setName("toAccount"); amountField.setName("amount");
        operationBox.setName("operation");
        setLayout(new BorderLayout(10, 12));
        setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        JPanel top = new JPanel(new BorderLayout(0, 10));
        String explanation = "Money operations — enter amounts such as 100 or 100.50.";
        top.add(new JLabel(explanation), BorderLayout.NORTH);
        JPanel form = new JPanel(new GridLayout(4, 2, 8, 8));
        form.add(new JLabel("Operation")); form.add(operationBox);
        form.add(new JLabel("From account (withdrawal / transfer)")); form.add(fromField);
        form.add(new JLabel("To account (deposit / transfer)")); form.add(toField);
        form.add(new JLabel("Amount")); form.add(amountField);
        top.add(form, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new GridLayout(1, 2, 8, 8));
        submitButton.addActionListener(event -> performOperation());
        JButton clearButton = new JButton("Clear Fields");
        clearButton.addActionListener(event -> clearFields());
        buttons.add(submitButton); buttons.add(clearButton);
        top.add(buttons, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);
        operationBox.addActionListener(event -> updateForm());

        receiptModel = new DefaultTableModel(new String[]{"ID", "Type", "From", "To", "Amount", "Date/time"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable receiptTable = new JTable(receiptModel);
        receiptTable.setName("receiptTable");
        receiptTable.setRowHeight(26);
        JPanel receipt = new JPanel(new BorderLayout(0, 8));
        receipt.add(new JLabel("Last successful operation (not the full history)"), BorderLayout.NORTH);
        receipt.add(new JScrollPane(receiptTable), BorderLayout.CENTER);
        add(receipt, BorderLayout.CENTER);
        updateForm();
    }

    private void updateForm() {
        String operation = (String) operationBox.getSelectedItem();
        fromField.setEnabled(!"Deposit".equals(operation));
        toField.setEnabled(!"Withdrawal".equals(operation));
        if ("Deposit".equals(operation)) {
            submitButton.setText("Deposit Money");
        } else if ("Withdrawal".equals(operation)) {
            submitButton.setText("Withdraw Money");
        } else {
            submitButton.setText("Transfer Money");
        }
    }

    private void performOperation() {
        receiptModel.setRowCount(0); // A failed/uncertain call must not show an old receipt.
        try {
            BigDecimal amount = readAmount();
            String operation = (String) operationBox.getSelectedItem();
            Transaction transaction;
            if ("Deposit".equals(operation)) {
                int to = readAccountNumber(toField);
                transaction = transactionManager.deposit(to, amount);
            } else if ("Withdrawal".equals(operation)) {
                int from = readAccountNumber(fromField);
                transaction = transactionManager.withdraw(from, amount);
            } else {
                int from = readAccountNumber(fromField);
                int to = readAccountNumber(toField);
                transaction = transactionManager.transfer(from, to, amount);
            }
            receiptModel.setRowCount(0);
            receiptModel.addRow(new Object[]{transaction.getTransactionId(), transaction.getTransactionType(),
                    transaction.getFromAccountNumber(), transaction.getToAccountNumber(),
                    transaction.getAmount().toPlainString(), transaction.getDateTime()});
            amountField.setText(""); // Reduces accidental repeat submissions.
            // The manager has confirmed commit. A later read failure is NOT a failed payment.
            String message;
            try {
                message = transaction.getTransactionType() + " successful. ID: " + transaction.getTransactionId();
                if (transaction.getFromAccountNumber() != 0) {
                    message += "\nSource current balance: " + balanceText(transaction.getFromAccountNumber());
                }
                if (transaction.getToAccountNumber() != 0) {
                    message += "\nDestination current balance: " + balanceText(transaction.getToAccountNumber());
                }
            } catch (IllegalArgumentException refreshError) {
                message = "Transaction committed successfully. ID: " + transaction.getTransactionId()
                        + "\nBalance refresh is unavailable. Check saved history/balances; do not repeat this transaction.";
            }
            showMessage(message, false);
        } catch (IllegalArgumentException exception) {
            if (exception.getMessage().contains("outcome is uncertain")) { amountField.setText(""); }
            showMessage(exception.getMessage(), true);
        }
    }

    // Tests can capture messages without opening modal dialogs.
    protected void showMessage(String message, boolean error) {
        if (error) {
            JOptionPane.showMessageDialog(this, message, "Transaction error", JOptionPane.ERROR_MESSAGE);
        } else {
            JOptionPane.showMessageDialog(this, message);
        }
    }

    private BigDecimal readAmount() {
        String text = amountField.getText().trim();
        // Plain decimal notation only; reject commas, exponents and malformed text.
        if (!text.matches("[0-9]+(\\.[0-9]{1,2})?")) {
            throw new IllegalArgumentException("Enter a positive amount with at most two decimals, for example 100.50.");
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid amount.");
        }
    }

    private int readAccountNumber(JTextField field) {
        try {
            int number = Integer.parseInt(field.getText().trim());
            if (number <= 0) { throw new NumberFormatException(); }
            return number;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Enter a positive whole-number account number.");
        }
    }

    private String balanceText(int accountNumber) {
        return accountManager.searchAccount(accountNumber).getBalance().toPlainString();
    }

    private void clearFields() {
        fromField.setText(""); toField.setText(""); amountField.setText("");
        operationBox.setSelectedIndex(0);
        receiptModel.setRowCount(0);
    }
}
