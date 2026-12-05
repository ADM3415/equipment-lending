# Automatic loan IDs — distribution update

## Behavior

Normal loan registration no longer accepts a manual loan ID. MySQL assigns the ID when the new ACTIVE loan is inserted. JDBC retrieves that key before returning the `Loan`; the same caller-managed transaction updates the equipment status and commits. Existing business checks, seven-day borrowing period, student/item locks, and rollback behavior remain in place. The old explicit-ID overload remains available for legacy tests and controlled programmatic use. Student, staff, teacher, and inventory IDs remain manually assigned institutional identifiers.

Charges, invoices and payments already use MySQL-generated IDs. The charge ID requested by the invoice and payment interfaces identifies an **existing charge**, not a new transaction ID. On-time undamaged returns do not necessarily create a charge; a late return can be used to test automatic charge and invoice creation. IDs may contain gaps and must not be treated as consecutive record counts.

## Apply source/schema update

1. Close all application instances. Extract this patch into the project root.
2. Run `powershell -ExecutionPolicy Bypass -File .\Update-LoanIdSchema.ps1` from that directory. It edits only the expected loans table definition in `database/schema.sql` and synchronizes `src/main/resources/setup/schema.sql`. It does **not** execute SQL against a database. If the expected definition is absent, it stops rather than overwriting a different schema.
3. New databases created by the setup wizard will automatically use the updated schema. The original SQL dump contains DROP TABLE statements and must never be imported into an existing populated database to perform this upgrade.

## Existing databases (one-time migration)

Back up each database, including the test schema and any existing demonstration or production databases. Stop all application instances and other writers. Connect using a MySQL administrator account in MySQL Workbench, select the specific database, and open `database/migrations/003_auto_loan_ids.sql`.

Run the three pre-check queries first. Confirm that the selected database is the one you intend to migrate, that all loan IDs are positive, and that `loans.id` is the original signed `INT NOT NULL` primary key with `loans_chk_1`. If `Extra` already shows `auto_increment`, skip the ALTER. Otherwise run the migration statements and verify `Extra = auto_increment` and `orphan_charges = 0`. The migration does not renumber existing loans, delete records, change the ID type, or remove foreign keys. It removes the old ID positivity CHECK because MySQL disallows that constraint on AUTO_INCREMENT columns; the application continues to enforce positive IDs. Foreign key checks are suspended only for the migration session and restored immediately. If an ALTER fails, stop, restore session checks or close the SQL connection, and investigate before retrying. MySQL DDL is not rolled back with an ordinary transaction.

An existing configured database is **not automatically altered** by the installer or wizard. The dedicated runtime user has intentionally limited privileges. The administrator must perform this one-time migration on each database that predates the new version. For a fresh installation no migration is needed.

## Verification

Point the existing environment variables to `equipment_lending_schema_test` (not production). Apply the migration to this test database first. Run:

```powershell
& "C:\tools\apache-maven-3.9.16\bin\mvn.cmd" test-compile
& "C:\tools\apache-maven-3.9.16\bin\mvn.cmd" org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=org.example.equipmentlending.GeneratedLoanIdTest" "-Dexec.classpathScope=test" "-Dcom.mysql.cj.disableAbandonedConnectionCleanup=true"
powershell -ExecutionPolicy Bypass -File .\run-tests.ps1
```

The new integration test uses isolated fixture IDs, registers two loans without supplied IDs, verifies persisted distinct IDs and the due date, rejects a third active loan, verifies the rejected equipment remains in stock, and removes its fixtures. It refuses to write outside `equipment_lending_schema_test`. Auto-increment counters may advance even when test fixtures are removed. Run with no other test or application instance modifying the test database.

Then launch StaffDashboard and verify that Register Loan has only Student ID, Item ID, Registering Staff ID and Borrowing Date; after a successful operation, the generated loan ID is displayed and can be located in Browse Records. Verify return, loss, charges, payment and invoice lookups using existing IDs. For a late return in the test database, use a valid historical borrow date more than seven days before the return date and a student without overdue loans or unpaid charges. Verify that the charge ID and subsequent invoice ID are generated automatically.

After tests pass, commit the source/schema/migration changes and rebuild the installer as the next release. Existing user-manual instructions or screenshots showing a manual loan ID field should be read with this change in mind.
