<<<<<<< HEAD
# Simple Banking Management System

A BCA educational desktop project built with Core Java, Swing, JDBC, Maven and MySQL/MariaDB. It manages customers and accounts, performs deposits/withdrawals/transfers, shows saved transaction history, calculates a dashboard and exports reports as CSV.

Normal startup uses `simple_banking_db`. Memory mode is retained only for explicit automated tests. This is a classroom application, not a production banking service.

## Objectives and technologies

The project demonstrates classes and objects, encapsulation, constructors, methods, ArrayList, conditions/loops, exception handling, GUI events, database relationships, exact money calculations, JDBC transactions and file handling.

| Technology | Purpose |
|---|---|
| Java 17 or newer | Core language and standard library; Maven compiles for Java 17 |
| Swing | JFrame, panels, forms, buttons, tables and dialogs |
| JDBC | Connection, PreparedStatement and ResultSet |
| MariaDB/MySQL | Persistent customers, accounts and transaction history |
| Maven | Build and dependency management |
| Connector/J 8.4.0 | JDBC driver configured in pom.xml |

The verified local server is XAMPP MariaDB 10.4.28 on localhost:3306. The project does not depend on the old JavaFX project or its `banking_system` database.

## Modules and usage

1. **Customers:** add, view, search by ID, update and delete. Name is required; email has a basic format and must be unique ignoring case; phone has exactly 10 digits. Name/email limits match the database. Selecting a row fills the form. Clear Fields clears the form, not saved records. Delete asks for confirmation and refuses customers linked to accounts.
2. **Accounts:** create Savings/Current accounts for saved customer IDs, view/search and activate/deactivate. New accounts start Active with balance 0.00. Customer relationships and statuses persist.
3. **Transactions:** select Deposit, Withdrawal or Transfer in the combo box. The shared action button changes its label accordingly. Deposit uses To account; withdrawal uses From account; transfer uses both. Amounts must be positive plain decimals with at most two decimal places and cannot exceed 9999999999999.99. Inactive/missing accounts, insufficient funds, same-account transfers and resulting balance overflow are rejected. A receipt and success message appear only after confirmed commit.
4. **Transaction History:** view all, search ID, filter either account endpoint and choose All/Deposit/Withdrawal/Transfer. Nonblank filters combine with AND. Refresh preserves filters; View All/Clear Filters and reopening the page reset them. Empty results show a helpful message. Records cannot be edited or deleted through the interface.
5. **Dashboard:** current customer/account/Active counts, combined account balance, transaction count and total deposited/withdrawn/transferred. It reflects **all persisted database records**, not just demonstration records. Each transfer contributes once to transfer totals and does not change combined balance. Refresh recalculates values.
6. **Reports:** choose Account Report or Transaction Report, then Generate/Refresh. Account Reports show current customer names and balances. Transaction Reports show saved records. Export CSV saves the displayed snapshot; refresh first for newer data. Headers, two-decimal money, UTF-8, commas, quotes and line breaks are handled. Existing files require confirmation. Cancel/No leaves the destination unchanged.

All tables are read-only views; validated forms perform changes. Data remains in MySQL after restarting the Java application. Old ArrayList sessions are not automatically uploaded.

## Simple project structure

```text
pom.xml
config/database.properties.example
config/database.properties           # private, ignored; never commit
sql/banking.sql                     # approved table definitions
src/main/java/com/simplebanking/
```

| Layer/file | What it does |
|---|---|
| Main | Starts the Swing window on its event thread; reports startup database errors |
| BankingGUI | Builds navigation and shares one set of managers across screens |
| Customer, Account, Transaction | Model objects holding fields and getters; Customer/Account also have setters |
| CustomerManager, AccountManager, TransactionManager | Validation and public operations; choose database or explicit test memory mode |
| CustomerDAO, AccountDAO, TransactionDAO | Prepared SQL and database resource handling |
| CustomerPanel, AccountPanel, TransactionPanel | Forms and button events |
| TransactionHistoryPanel, DashboardPanel, ReportsPanel | Display saved records/statistics and reports |
| DatabaseConnection | Reads private properties and opens a JDBC connection |

A typical call is `button → panel → manager → DAO → database`. A SELECT returns rows that become model objects; the panel uses their getters to build table rows. Database-mode managers request current data rather than maintaining an unsynchronized record cache. Temporary lists used for table display are not separate banking storage.

`new CustomerManager()` means database mode. `new CustomerManager(false)` means explicit isolated memory mode; AccountManager normally follows that mode. Normal Main never automatically switches to memory when MySQL fails. Tests can pass a memory manager into BankingGUI without touching real data.

## Database tables and relationships

| Table | Columns |
|---|---|
| customers | customer_id INT primary key; name VARCHAR(255); unique email VARCHAR(254); phone CHAR(10) |
| accounts | account_number INT primary key; customer_id INT foreign key; account_type VARCHAR(10); balance DECIMAL(15,2); status VARCHAR(8) |
| transactions | transaction_id INT primary key; transaction_type VARCHAR(10); nullable from_account_number/to_account_number INT foreign keys; amount DECIMAL(15,2); date_time DATETIME |

One customer can have many accounts. Each transaction references its source and/or destination account. A transfer is **one row with both account numbers**. In Java, 0 represents money outside the bank; JDBC maps it to SQL NULL for a deposit source or withdrawal destination. No fake account 0 is created.

Foreign keys use RESTRICT, not cascading deletion. CHECK constraints validate positive IDs, account type/status, nonnegative balances, positive amounts and the valid deposit/withdrawal/transfer account shapes. Java validation remains necessary: DECIMAL conversion alone is not a substitute for rejecting extra fractional digits.

IDs are manually generated, not AUTO_INCREMENT. A named database lock coordinates MAX(id)+1 among cooperating application instances. Customers start at 1; accounts start at 1001; transaction IDs start at 1. The primary key rejects collisions from external writers ignoring the lock. This is not an everlasting sequence: deleting the highest rows administratively can allow reuse. There is no account/history deletion feature in the normal interface.

## JDBC transactions and money: viva explanation

- **BigDecimal:** decimal money is constructed from text, such as `new BigDecimal("5000.00")`. add/subtract return new values; compareTo checks amounts and funds. No double/float is used for money.
- **Connection:** represents communication with MySQL. Each money operation opens one connection and calls setAutoCommit(false).
- **PreparedStatement:** SQL contains `?` placeholders; setter methods bind values rather than joining user input into SQL.
- **ResultSet:** provides rows returned by SELECT; a while loop reads values with getters.
- **SELECT FOR UPDATE:** locks the affected account rows while checking current balances and Active status. A transfer locks the lower account number first.
- **commit():** saves the balance UPDATE(s) and exactly one history INSERT together, only after all required work succeeds.
- **rollback():** undoes pending balance/history changes when validation or SQL fails before commit. A transfer cannot leave only its debit committed.
- **ID coordination:** TransactionDAO takes the transaction-ID named lock before any account-row lock and holds it through commit/rollback. All cooperating money operations follow the same order. Connection close is a backup for releasing locks. Resources are closed without reusing an unresolved transaction connection.
- **Uncertain commit:** losing the commit acknowledgement does not establish whether the server saved the operation. The application warns to inspect saved balances/history before retrying, returns no success receipt and never retries automatically. If commit is known to have succeeded but a later table/balance refresh fails, it explicitly reports the save as successful with a refresh warning.
- **Exceptions:** validation uses IllegalArgumentException; DAOs handle IOException/SQLException and show safe messages without passwords or raw authentication details. try-with-resources closes JDBC statements/result sets and most connection scopes; TransactionDAO closes its manually managed transaction connection in finally.
- **File handling:** ReportsPanel uses a UTF-8 BufferedWriter. Loops write column names and rows. Every field is quoted and embedded quotation marks are doubled, preserving commas and line breaks inside cells. JFileChooser selects the destination; overwrite requires confirmation.

## Running on your Mac

1. Install/use JDK 17+ and Maven. Check `java -version` and `mvn -version`.
2. Start MariaDB/MySQL in XAMPP. The configured instance is localhost:3306.
3. If the private file is missing, copy `config/database.properties.example` to `config/database.properties`. **Do not overwrite an existing configured file.** Enter your database username/password locally. Never paste passwords into chat or place them in Java/documentation. Do not assume a blank password. Set owner-only permissions with `chmod 600 config/database.properties`.
4. Keep this project URL:

   ```properties
   db.url=jdbc:mysql://localhost:3306/simple_banking_db?connectTimeout=5000&socketTimeout=5000
   ```

   Properties are read as UTF-8. A literal backslash in a properties value must be escaped as two backslashes. The real file is ignored by Git and is outside Maven resources.
5. From the project root:

   ```sh
   cd /Users/sumeet/Desktop/SimpleBankingSystem
   mvn clean compile
   mvn exec:java -Dexec.args="--test-db"
   mvn exec:java
   ```

The driver is loaded through Maven's runtime classpath. Running plain `java -jar` is not configured by this project. No packaging or deployment is part of Phase 7.6.

## Database setup: protect existing data

The current database/tables are already created. Normal startup and the --test-db connection check do not create or reset schema.

For a new machine only, an administrator should first inspect:

```sql
SELECT SCHEMA_NAME FROM information_schema.SCHEMATA
WHERE SCHEMA_NAME = 'simple_banking_db';

SELECT TABLE_NAME FROM information_schema.TABLES
WHERE TABLE_SCHEMA = 'simple_banking_db';
```

If the database is missing, obtain approval for creating that **new** database. If it exists, preserve it. Import `sql/banking.sql` through the administrator's phpMyAdmin session only after confirming the target is simple_banking_db and no conflicting tables exist. The script selects this database and defines its three tables; it does not create the database. IF NOT EXISTS does not validate an existing table's structure, so stop on any mismatch. Never drop/reset an existing database or disable foreign keys.

Use a local application account with SELECT/INSERT/UPDATE/DELETE only on the exact simple_banking_db database. Schema setup belongs to an administrator; application privileges need not be expanded. Do not alter root authentication. Do not run anything against banking_system or the old JavaFX project.

## Verification

Test sources, the test runner, historical repair scripts and saved review results have been removed. To rebuild and check the database connection without changing records:

```sh
mvn clean compile
mvn exec:java -Dexec.args="--test-db"
```

Start the application with `mvn exec:java`. Check navigation, forms and report export manually when preparing a demonstration.

## Likely BCA viva questions

1. **What is your project?** A Swing banking application that stores customers, accounts and transactions in MySQL and exports reports.
2. **What is a class?** A definition of fields and methods; Customer is one example.
3. **What is an object?** An instance such as one Customer created with `new Customer(...)`.
4. **What does a constructor do?** It initializes an object; Account's constructor receives its number, customer ID, type, balance and status.
5. **Why use `this`?** It identifies the current object's fields when parameters have the same names.
6. **What is encapsulation?** Fields are private and are accessed through methods such as getters/setters.
7. **Why use getters and setters?** They provide controlled access to an object's data. Transaction has getters only so ordinary code cannot edit history records.
8. **Where is inheritance used?** BankingGUI extends JFrame and each screen extends JPanel; table models override isCellEditable.
9. **What is an ArrayList?** A growable list of objects. Tests store memory-mode records in it; database reads also return lists for display.
10. **What is the difference between memory and database modes?** Memory records disappear when the process exits; database records survive restart. Mode is chosen explicitly, never as an error fallback.
11. **What is a JFrame?** The main desktop window. A JPanel groups controls inside it.
12. **How does a JButton work?** An event listener calls a method when the button is activated.
13. **What is ActionListener?** A listener interface for action events. Navigation uses an anonymous implementation; many buttons use simple lambda listeners.
14. **How does JTable show records?** DefaultTableModel holds display rows/columns and JTable renders them inside JScrollPane.
15. **Why are table cells read-only?** All changes must go through validation and the manager/DAO, rather than editing a display snapshot.
16. **What is JDBC?** Java's database-connectivity API, used here through Connector/J.
17. **What is DriverManager?** It opens a Connection using the configured JDBC URL and local credentials.
18. **Why PreparedStatement?** It binds values using placeholders and avoids constructing SQL from user input.
19. **What is ResultSet?** It lets us read SELECT results row by row using methods such as getInt/getString/getBigDecimal.
20. **Why BigDecimal rather than double?** Money needs exact decimal calculations; 0.10 + 0.20 should be exactly 0.30.
21. **What is a primary key?** A unique row identifier, such as accounts.account_number.
22. **What is a foreign key?** It links an account to its customer, or history to its source/destination accounts, and prevents invalid references.
23. **How do you generate IDs without AUTO_INCREMENT?** Use a named lock, read the current maximum, insert the next integer, and release the lock after completion.
24. **Why are MAX + 1 and a Java counter alone insufficient?** Separate app instances could choose the same ID. The server lock coordinates cooperating instances and the primary key rejects collisions.
25. **What does setAutoCommit(false) do?** It groups balance/history changes until commit or rollback.
26. **Why does transfer need a transaction?** Debit, credit and one history record must be saved together or all undone.
27. **What is SELECT FOR UPDATE?** It locks the account rows so another writer cannot modify the checked balances until this transaction finishes.
28. **How do you reduce lock-order problems?** Take the transaction-ID lock first, then transfer account rows in ascending account-number order.
29. **What if commit acknowledgement is lost?** Report an uncertain outcome and inspect saved data before any retry; do not claim definite failure or retry automatically.
30. **How is CSV saved?** BufferedWriter writes UTF-8 headers and displayed rows; quoting escapes commas, quotation marks and line breaks.
31. **How is duplicate email prevented?** Java checks ignoring case and the database has a unique email index.
32. **Can customers with accounts be deleted?** No. The manager checks real accounts and the database foreign key independently protects the relationship.
33. **Why do transactions use NULL account endpoints?** Deposit has no internal sender and withdrawal has no internal receiver; Java maps that NULL to its marker 0.
34. **Does the dashboard only show demonstration data?** No. It includes every saved record; tests compare baseline totals plus their own fixture changes.
35. **What are your main limitations?** No login/roles or production audit/reconciliation system, simple serialized ID allocation, synchronous Swing database calls and refresh-based reporting.

## Honest limitations and demonstration readiness

- Educational local desktop app, not production banking software; no authentication/authorization UI, interest calculation, currencies, scheduled jobs or immutable external audit service.
- Named transaction-ID locking serializes cooperating money operations. Concurrency tests are bounded, not a high-load guarantee. External writers must obey the coordination rules.
- Schema has no idempotency key. A genuinely uncertain commit needs manual reconciliation before retrying. Do not demonstrate an uncertain operation by interrupting the shared server.
- Screens are refreshed snapshots, not one globally atomic reporting snapshot across every table. JDBC runs on Swing's event thread; a slow database can pause the interface.
- Dates are local date/time without a stored timezone. Name length uses Java String.length, which is conservative for supplementary Unicode characters. Email checking is basic, not a full email-standard parser.
- Real network failure during commit, server crash recovery, a real induced server deadlock, native file-dialog behavior, full keyboard interaction and complete visual quality are not claimed as automatically verified.
- All tests use identified fixtures and clean up only those rows in foreign-key order. No existing real customer data is reset.

A classroom demonstration requires XAMPP/configuration to be available and manual checks of the application screens and workflows.
=======
# SimpleBankingSystem
A Java-based Banking Management System using Swing, JDBC, MySQL and Maven.
>>>>>>> ca961e0e3a1ca9d6bfc9be878b561b8172978803
