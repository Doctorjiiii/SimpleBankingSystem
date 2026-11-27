package com.simplebanking;

import java.util.ArrayList;

/** Uses MySQL normally; explicit memory mode supports isolated regression tests. */
public class CustomerManager {
    private ArrayList<Customer> customers = new ArrayList<>();
    private int nextCustomerId = 1;
    private AccountManager accountManager;
    private boolean databaseEnabled;
    private CustomerDAO customerDAO;

    public CustomerManager() { this(true); }

    // false is only for explicitly isolated tests; database failures NEVER switch modes.
    public CustomerManager(boolean databaseEnabled) {
        this.databaseEnabled = databaseEnabled;
        if (databaseEnabled) { customerDAO = new CustomerDAO(); }
    }

    public boolean isDatabaseEnabled() { return databaseEnabled; }

    // The account manager supplies this link when the account module is created.
    public void setAccountManager(AccountManager accountManager) {
        this.accountManager = accountManager;
    }

    public Customer addCustomer(String name, String email, String phone) {
        validateDetails(name, email, phone, -1);
        if (databaseEnabled) {
            return customerDAO.addCustomer(name.trim(), email.trim(), phone.trim());
        }
        Customer customer = new Customer(nextCustomerId, name.trim(), email.trim(), phone.trim());
        customers.add(customer);
        nextCustomerId++; // Deleted IDs are not reused during this run.
        return copyCustomer(customer);
    }

    public ArrayList<Customer> getAllCustomers() {
        if (databaseEnabled) { return customerDAO.getAllCustomers(); }
        // Return copies so callers cannot accidentally change the stored records.
        ArrayList<Customer> result = new ArrayList<>();
        for (Customer customer : customers) {
            result.add(copyCustomer(customer));
        }
        return result;
    }

    public Customer searchCustomer(int customerId) {
        if (databaseEnabled) { return customerDAO.searchCustomer(customerId); }
        for (Customer customer : customers) {
            if (customer.getCustomerId() == customerId) {
                return copyCustomer(customer);
            }
        }
        return null;
    }

    public void updateCustomer(int customerId, String name, String email, String phone) {
        validateDetails(name, email, phone, customerId);
        if (databaseEnabled) {
            customerDAO.updateCustomer(customerId, name.trim(), email.trim(), phone.trim());
            return;
        }
        for (Customer customer : customers) {
            if (customer.getCustomerId() == customerId) {
                customer.setName(name.trim());
                customer.setEmail(email.trim());
                customer.setPhone(phone.trim());
                return;
            }
        }
        throw new IllegalArgumentException("No customer found with ID " + customerId + ".");
    }

    public void deleteCustomer(int customerId) {
        if (accountManager != null && accountManager.hasAccountsForCustomer(customerId)) {
            throw new IllegalArgumentException("This customer has accounts and cannot be deleted.");
        }
        if (databaseEnabled) { customerDAO.deleteCustomer(customerId); return; }
        for (int index = 0; index < customers.size(); index++) {
            if (customers.get(index).getCustomerId() == customerId) {
                customers.remove(index);
                return;
            }
        }
        throw new IllegalArgumentException("No customer found with ID " + customerId + ".");
    }

    private void validateDetails(String name, String email, String phone, int currentId) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Customer name cannot be empty.");
        }
        if (name.trim().length() > 255) {
            throw new IllegalArgumentException("Customer name must not exceed 255 characters.");
        }
        // A basic classroom email check: text, @, domain, dot and an extension.
        if (email == null || !email.trim().matches("[A-Za-z0-9_+%-]+(?:\\.[A-Za-z0-9_+%-]+)*@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}")) {
            throw new IllegalArgumentException("Enter a valid email, for example name@example.com.");
        }
        if (email.trim().length() > 254) {
            throw new IllegalArgumentException("Email must not exceed 254 characters.");
        }
        if (phone == null || !phone.trim().matches("[0-9]{10}")) {
            throw new IllegalArgumentException("Phone number must contain exactly 10 digits.");
        }
        for (Customer customer : getAllCustomers()) {
            if (customer.getCustomerId() != currentId
                    && customer.getEmail().equalsIgnoreCase(email.trim())) {
                throw new IllegalArgumentException("Another customer already uses this email address.");
            }
        }
    }

    private Customer copyCustomer(Customer customer) {
        return new Customer(customer.getCustomerId(), customer.getName(),
                customer.getEmail(), customer.getPhone());
    }
}
