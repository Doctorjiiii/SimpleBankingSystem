package com.simplebanking;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/** Builds read-only report rows from current managers and exports the displayed rows. */
public class ReportsPanel extends JPanel {
    private CustomerManager customerManager;
    private AccountManager accountManager;
    private TransactionManager transactionManager;
    private JComboBox<String> reportTypeBox = new JComboBox<>(
            new String[]{"Account Report", "Transaction Report"});
    private DefaultTableModel tableModel;
    private JButton exportButton;
    private JLabel resultLabel = new JLabel();

    public ReportsPanel(CustomerManager customerManager, AccountManager accountManager,
                        TransactionManager transactionManager) {
        this.customerManager = customerManager;
        this.accountManager = accountManager;
        this.transactionManager = transactionManager;
        setLayout(new BorderLayout(10, 12));
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        JPanel top = new JPanel(new GridLayout(2, 1, 8, 8));
        JPanel selection = new JPanel(new BorderLayout(10, 0));
        selection.add(new JLabel("Report type"), BorderLayout.WEST);
        selection.add(reportTypeBox, BorderLayout.CENTER);
        top.add(selection);
        JPanel buttons = new JPanel(new GridLayout(1, 3, 8, 8));
        JButton generate = new JButton("Generate Report");
        generate.addActionListener(event -> refreshWithMessage());
        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(event -> refreshWithMessage());
        exportButton = new JButton("Export CSV");
        exportButton.addActionListener(event -> chooseExportFile());
        buttons.add(generate); buttons.add(refresh); buttons.add(exportButton);
        top.add(buttons);
        add(top, BorderLayout.NORTH);

        tableModel = new DefaultTableModel() {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable reportTable = new JTable(tableModel);
        reportTable.setRowHeight(26);
        reportTable.getTableHeader().setReorderingAllowed(false);
        reportTable.setName("reportTable");
        reportTypeBox.setName("reportType");
        add(new JScrollPane(reportTable), BorderLayout.CENTER);
        add(resultLabel, BorderLayout.SOUTH);
        reportTypeBox.addActionListener(event -> refreshWithMessage());
        refreshReport();
    }

    private void refreshWithMessage() {
        try { refreshReport(); }
        catch (IllegalArgumentException exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Database error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Reload the selected report, including current customer names and balances. */
    public void refreshReport() {
        exportButton.setEnabled(false);
        // Build display rows first. A read failure must not leave a partial report.
        java.util.ArrayList<Object[]> rows = new java.util.ArrayList<>();
        String[] columns;
        try {
            if ("Account Report".equals(reportTypeBox.getSelectedItem())) {
                columns = new String[]{"Account Number", "Customer ID", "Customer Name", "Account Type", "Balance", "Status"};
                for (Account account : accountManager.getAllAccounts()) {
                    Customer customer = customerManager.searchCustomer(account.getCustomerId());
                    String name = "Customer unavailable";
                    if (customer != null) { name = customer.getName(); }
                    rows.add(new Object[]{account.getAccountNumber(), account.getCustomerId(), name,
                            account.getAccountType(), account.getBalance().setScale(2).toPlainString(), account.getStatus()});
                }
            } else {
                columns = new String[]{"Transaction ID", "Type", "From Account", "To Account", "Amount", "Date and Time"};
                for (Transaction transaction : transactionManager.getAllTransactions()) {
                    rows.add(new Object[]{transaction.getTransactionId(), transaction.getTransactionType(),
                            transaction.getFromAccountNumber(), transaction.getToAccountNumber(),
                            transaction.getAmount().setScale(2).toPlainString(), transaction.getDateTime()});
                }
            }
        } catch (IllegalArgumentException exception) {
            resultLabel.setText("Report refresh failed. Previous report retained; export unavailable until refreshed.");
            throw exception;
        }
        tableModel.setRowCount(0);
        tableModel.setColumnIdentifiers(columns);
        for (Object[] row : rows) { tableModel.addRow(row); }
        exportButton.setEnabled(true);
        resultLabel.setText("Rows: " + tableModel.getRowCount() + " | Export saves the currently displayed report.");
    }

    private void chooseExportFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export displayed report as CSV");
        if ("Account Report".equals(reportTypeBox.getSelectedItem())) {
            chooser.setSelectedFile(new File("account-report.csv"));
        } else {
            chooser.setSelectedFile(new File("transaction-report.csv"));
        }
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) { return; }
        try {
            File file = chooser.getSelectedFile();
            if (exportToFile(file)) {
                JOptionPane.showMessageDialog(this, "CSV exported successfully:\n" + file.getAbsolutePath());
            }
        } catch (IOException | SecurityException exception) {
            JOptionPane.showMessageDialog(this, "Could not export CSV. Check the file location and write permissions.",
                    "Export error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Ask before replacing a file. A declined confirmation leaves it unchanged. */
    public boolean exportToFile(File file) throws IOException {
        if (!exportButton.isEnabled()) {
            throw new IOException("This report is unavailable; no export was written.");
        }
        boolean overwrite = false;
        if (file.exists()) {
            overwrite = confirmOverwrite(file);
            if (!overwrite) { return false; }
        }
        // CREATE_NEW refuses a file that appeared after our existence check.
        // TRUNCATE_EXISTING is used only after the user approved replacement.
        try (BufferedWriter writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8,
                StandardOpenOption.WRITE,
                overwrite ? StandardOpenOption.TRUNCATE_EXISTING : StandardOpenOption.CREATE_NEW)) {
            for (int column = 0; column < tableModel.getColumnCount(); column++) {
                if (column > 0) { writer.write(","); }
                writer.write(escapeCsv(tableModel.getColumnName(column)));
            }
            writer.write("\r\n");
            for (int row = 0; row < tableModel.getRowCount(); row++) {
                for (int column = 0; column < tableModel.getColumnCount(); column++) {
                    if (column > 0) { writer.write(","); }
                    writer.write(escapeCsv(String.valueOf(tableModel.getValueAt(row, column))));
                }
                writer.write("\r\n");
            }
        }
        return true;
    }

    protected boolean confirmOverwrite(File file) {
        return JOptionPane.showConfirmDialog(this, "Replace existing file?\n" + file.getAbsolutePath(),
                "Confirm overwrite", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    private String escapeCsv(String text) {
        // Quote every cell. Inside a quoted CSV field, a quote becomes two quotes.
        // Commas and line breaks then remain part of the field instead of new cells.
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
