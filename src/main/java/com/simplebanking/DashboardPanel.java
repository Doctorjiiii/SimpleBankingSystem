package com.simplebanking;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import java.math.BigDecimal;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** Calculates current statistics from the same managers used by the other screens. */
public class DashboardPanel extends JPanel {
    private CustomerManager customerManager;
    private AccountManager accountManager;
    private TransactionManager transactionManager;
    private JLabel[] valueLabels = new JLabel[8];

    public DashboardPanel(CustomerManager customerManager, AccountManager accountManager,
                          TransactionManager transactionManager) {
        this.customerManager = customerManager;
        this.accountManager = accountManager;
        this.transactionManager = transactionManager;
        setLayout(new BorderLayout(12, 16));
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        JPanel header = new JPanel(new BorderLayout());
        JLabel title = new JLabel("Dashboard");
        title.setFont(new Font("SansSerif", Font.BOLD, 24));
        header.add(title, BorderLayout.WEST);
        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(event -> {
            try { refreshDashboard(); }
            catch (IllegalArgumentException exception) {
                javax.swing.JOptionPane.showMessageDialog(this, exception.getMessage(), "Database error", javax.swing.JOptionPane.ERROR_MESSAGE);
            }
        });
        header.add(refresh, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        JPanel statistics = new JPanel(new GridLayout(4, 2, 12, 12));
        String[] names = {"Total Customers", "Total Accounts", "Total Active Accounts",
                "Total Bank Balance", "Total Number of Transactions", "Total Deposited Amount",
                "Total Withdrawn Amount", "Total Transferred Amount"};
        for (int index = 0; index < names.length; index++) {
            JPanel card = new JPanel(new GridLayout(2, 1, 0, 4));
            card.setBackground(new Color(233, 239, 246));
            card.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
            card.add(new JLabel(names[index]));
            valueLabels[index] = new JLabel();
            valueLabels[index].setName(names[index]);
            valueLabels[index].setFont(new Font("SansSerif", Font.BOLD, 22));
            card.add(valueLabels[index]);
            statistics.add(card);
        }
        add(statistics, BorderLayout.CENTER);
        String note = "Current in-memory data. Transfers move money inside the bank.";
        if (transactionManager.isDatabaseEnabled()) {
            note = "Saved MySQL data. Transfers move money inside the bank.";
        }
        add(new JLabel(note), BorderLayout.SOUTH);
        refreshDashboard();
    }

    /** Recompute totals rather than storing a second set of banking records. */
    public void refreshDashboard() {
        int customerCount = customerManager.getAllCustomers().size();
        java.util.ArrayList<Account> savedAccounts = accountManager.getAllAccounts();
        java.util.ArrayList<Transaction> savedTransactions = transactionManager.getAllTransactions();
        int activeAccounts = 0;
        BigDecimal bankBalance = new BigDecimal("0.00");
        for (Account account : savedAccounts) {
            bankBalance = bankBalance.add(account.getBalance());
            if ("Active".equals(account.getStatus())) { activeAccounts++; }
        }
        BigDecimal deposited = new BigDecimal("0.00");
        BigDecimal withdrawn = new BigDecimal("0.00");
        BigDecimal transferred = new BigDecimal("0.00");
        for (Transaction transaction : savedTransactions) {
            if ("Deposit".equals(transaction.getTransactionType())) {
                deposited = deposited.add(transaction.getAmount());
            } else if ("Withdrawal".equals(transaction.getTransactionType())) {
                withdrawn = withdrawn.add(transaction.getAmount());
            } else if ("Transfer".equals(transaction.getTransactionType())) {
                transferred = transferred.add(transaction.getAmount());
            }
        }
        valueLabels[0].setText(String.valueOf(customerCount));
        valueLabels[1].setText(String.valueOf(savedAccounts.size()));
        valueLabels[2].setText(String.valueOf(activeAccounts));
        valueLabels[3].setText(bankBalance.setScale(2).toPlainString());
        valueLabels[4].setText(String.valueOf(savedTransactions.size()));
        valueLabels[5].setText(deposited.setScale(2).toPlainString());
        valueLabels[6].setText(withdrawn.setScale(2).toPlainString());
        valueLabels[7].setText(transferred.setScale(2).toPlainString());
    }
}
