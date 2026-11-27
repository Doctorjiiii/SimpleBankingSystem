-- Phase 7 Step 2: PROPOSED SCHEMA ONLY. Approval required before execution.
-- Read-only inspection on 26 October 2026 found NO tables in simple_banking_db.
-- Recheck before executing. IF NOT EXISTS does not validate an existing schema.
-- If any table already exists with a different definition, STOP and review it.
-- Run only with an administrator after approval; the app user has CRUD only.
-- No database creation, DROP, ALTER, data import or password changes are included.
USE simple_banking_db;

-- IDs come from Java: customers start at 1. Do not use AUTO_INCREMENT.
CREATE TABLE IF NOT EXISTS customers (
    customer_id INT NOT NULL,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(254) NOT NULL,
    phone CHAR(10) NOT NULL,
    PRIMARY KEY (customer_id),
    UNIQUE KEY uq_customers_email (email),
    CONSTRAINT chk_customer_id CHECK (customer_id > 0),
    CONSTRAINT chk_customer_name CHECK (CHAR_LENGTH(TRIM(name)) > 0),
    CONSTRAINT chk_customer_phone CHECK (phone REGEXP '^[0-9]{10}$')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Account numbers come from Java's counter starting at 1001, not a new DB ID.
CREATE TABLE IF NOT EXISTS accounts (
    account_number INT NOT NULL,
    customer_id INT NOT NULL,
    account_type VARCHAR(10) NOT NULL,
    balance DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    status VARCHAR(8) NOT NULL DEFAULT 'Active',
    PRIMARY KEY (account_number),
    CONSTRAINT fk_accounts_customer FOREIGN KEY (customer_id)
        REFERENCES customers(customer_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_account_number CHECK (account_number > 0),
    CONSTRAINT chk_account_type CHECK (account_type IN ('Savings', 'Current')),
    CONSTRAINT chk_account_status CHECK (status IN ('Active', 'Inactive')),
    CONSTRAINT chk_account_balance CHECK (balance >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- One row per successful operation; a transfer retains BOTH account numbers.
-- Java 0 (external money) maps to SQL NULL, and NULL maps back to Java 0.
CREATE TABLE IF NOT EXISTS transactions (
    transaction_id INT NOT NULL,
    transaction_type VARCHAR(10) NOT NULL,
    from_account_number INT NULL,
    to_account_number INT NULL,
    amount DECIMAL(15,2) NOT NULL,
    date_time DATETIME NOT NULL,
    PRIMARY KEY (transaction_id),
    CONSTRAINT fk_transactions_from FOREIGN KEY (from_account_number)
        REFERENCES accounts(account_number) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_transactions_to FOREIGN KEY (to_account_number)
        REFERENCES accounts(account_number) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_transaction_id CHECK (transaction_id > 0),
    CONSTRAINT chk_transaction_amount CHECK (amount > 0),
    CONSTRAINT chk_transaction_accounts CHECK (
        (transaction_type = 'Deposit'
            AND from_account_number IS NULL AND to_account_number IS NOT NULL)
        OR (transaction_type = 'Withdrawal'
            AND from_account_number IS NOT NULL AND to_account_number IS NULL)
        OR (transaction_type = 'Transfer'
            AND from_account_number IS NOT NULL AND to_account_number IS NOT NULL
            AND from_account_number <> to_account_number)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
