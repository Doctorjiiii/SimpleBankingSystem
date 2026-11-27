package com.simplebanking;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** A simple navigation window. Banking features will be added in later stages. */
public class BankingGUI extends JFrame {
    private JPanel content;
    private CustomerPanel customerPanel;
    private AccountPanel accountPanel;
    private TransactionPanel transactionPanel;
    private TransactionHistoryPanel transactionHistoryPanel;
    private DashboardPanel dashboardPanel;
    private ReportsPanel reportsPanel;

    public BankingGUI() { this(new CustomerManager()); }

    // Tests can pass an explicitly in-memory manager without touching real data.
    public BankingGUI(CustomerManager customerManager) {
        super("Simple Banking Management System");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(960, 600);
        setMinimumSize(new java.awt.Dimension(760, 460));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(new Color(24, 43, 70));
        header.setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));
        JLabel appTitle = new JLabel("Simple Banking Management System");
        appTitle.setForeground(Color.WHITE);
        appTitle.setFont(new Font("SansSerif", Font.BOLD, 24));
        header.add(appTitle, BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);

        JPanel navigation = new JPanel(new GridLayout(6, 1, 0, 12));
        navigation.setBackground(new Color(233, 239, 246));
        navigation.setBorder(BorderFactory.createEmptyBorder(24, 18, 24, 18));
        String[] pages = {"Dashboard", "Customers", "Accounts", "Transactions", "Transaction History", "Reports"};
        for (String page : pages) {
            JButton button = new JButton(page);
            button.setFont(new Font("SansSerif", Font.PLAIN, 15));
            button.setFocusPainted(false);
            // Each button changes the displayed heading and explanation.
            button.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent event) {
                    try {
                        showPage(page);
                    } catch (IllegalArgumentException exception) {
                        javax.swing.JOptionPane.showMessageDialog(BankingGUI.this, exception.getMessage(),
                                "Database error", javax.swing.JOptionPane.ERROR_MESSAGE);
                    }
                }
            });
            navigation.add(button);
        }
        add(navigation, BorderLayout.WEST);

        // All screens share the same managers and storage mode.
        AccountManager accountManager = new AccountManager(customerManager);
        customerPanel = new CustomerPanel(customerManager);
        accountPanel = new AccountPanel(accountManager);
        TransactionManager transactionManager = new TransactionManager(accountManager);
        transactionPanel = new TransactionPanel(transactionManager, accountManager);
        transactionHistoryPanel = new TransactionHistoryPanel(transactionManager);
        dashboardPanel = new DashboardPanel(customerManager, accountManager, transactionManager);
        reportsPanel = new ReportsPanel(customerManager, accountManager, transactionManager);
        content = new JPanel(new BorderLayout(0, 20));
        content.setBackground(new Color(248, 250, 253));
        content.setBorder(BorderFactory.createEmptyBorder(40, 36, 40, 36));
        add(content, BorderLayout.CENTER);

        String storageText = customerManager.isDatabaseEnabled()
                ? "Customers, accounts and transactions: MySQL" : "In-memory test mode";
        JLabel footer = new JLabel("BCA Project  |  " + storageText);
        footer.setBorder(BorderFactory.createEmptyBorder(14, 24, 14, 24));
        add(footer, BorderLayout.SOUTH);
        showPage("Dashboard");
    }

    private void showPage(String page) {
        // Reuse the same panel and manager so navigation preserves customers.
        // Fetch first so failed database reads leave the current page intact.
        if (page.equals("Transaction History")) { transactionHistoryPanel.refreshTable(); }
        if (page.equals("Accounts")) { accountPanel.refreshTable(); }
        if (page.equals("Customers")) { customerPanel.refreshTable(); }
        if (page.equals("Dashboard")) { dashboardPanel.refreshDashboard(); }
        if (page.equals("Reports")) { reportsPanel.refreshReport(); }
        content.removeAll();
        if (page.equals("Customers")) {
            content.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
            content.add(customerPanel, BorderLayout.CENTER);
        } else if (page.equals("Accounts")) {
            content.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
            content.add(accountPanel, BorderLayout.CENTER);
        } else if (page.equals("Transactions")) {
            content.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
            content.add(transactionPanel, BorderLayout.CENTER);
        } else if (page.equals("Transaction History")) {
            content.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
            content.add(transactionHistoryPanel, BorderLayout.CENTER);
        } else if (page.equals("Dashboard")) {
            content.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
            content.add(dashboardPanel, BorderLayout.CENTER);
        } else if (page.equals("Reports")) {
            content.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
            content.add(reportsPanel, BorderLayout.CENTER);
        }
        content.revalidate();
        content.repaint();
    }
}
