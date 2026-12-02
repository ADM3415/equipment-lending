# Equipment Lending

A software engineering learning project for student equipment loans, returns, charges, payment recording, and invoices.

Status updated: 2 December 2026. Core JDBC persistence, loan registration, loan returns, item repair declaration, payment recording, and invoice dispatch are implemented. The user reported all 14 test classes passing together on 2 December 2026 after the payment and money-validation milestone. This documentation update does not represent a new test run or a completed application.

## Implemented and tested

- Student, staff, teacher, item, loan, charge, payment, and invoice models and persistence.
- Loan registration with eligibility checks, a two-active-loan limit, item availability checks, transaction rollback, and concurrency tests.
- Loan returns by the borrowing student, staff, or teachers; processing staff are recorded separately.
- Late fees of 5.00 MAD per calendar day after the due date; no fee on the due date.
- Atomic return persistence, rejected repeat returns, and coordinated concurrent-return tests.
- Generated charge/payment IDs, partial and full payment restoration, and checks against duplicate, stale, foreign, or altered payment records.
- Invoice persistence and dispatch, including failed attempts, retries, and concurrent-dispatch tests.
- Schema recreation in a separate test database.
- Damage-condition and missing-description tests; damaged equipment cannot be lent again.
- Staff repair declaration with state checks, history preservation, rollback, and concurrent-repair tests.
- Transactional payment recording: partial/full payment, overpayment and paid-charge rejection, missing staff, rollback, and concurrent requests.
- Payment/charge amounts up to 9,999,999,999.99 MAD, with no fractional centimes or silent rounding.
- InvoiceDeliveryUncertainException for successful sending followed by save/commit failure.

## Current scope and next work

Damage handling records condition and description and makes the item unavailable for lending. It does not create a damage assessment or damage charge. Late fees still apply. Item availability requires both GOOD condition and IN_STOCK status. Loan.markAsReturned already rejects missing or blank descriptions for non-GOOD conditions; dedicated integration tests now pass.

Physical repairs are outside the project. JdbcItemRepairService lets staff declare an IN_STOCK, non-GOOD item fixed without rewriting historical loan records. It validates staff existence but does not persist a repair audit event. Transactional loss reporting, invoice-creation integration, and the user interface remain unfinished. Loss-charge pricing is unresolved. See [progress](docs/progress.md) for risks and next steps.

## Project layout

- `docs/requirements.md`: current business rules and open decisions.
- `docs/class-design.md`: implemented responsibilities and planned services.
- `docs/progress.md`: verified milestones, pending tests, and next steps.
- `docs/study-notes.md`: software engineering learning notes.
- `docs/diagrams/Loan.drawio`: updated use cases, selected class members/relationships, and JDBC service transaction boundaries (2 December 2026).
- `database/schema.sql`: exported MySQL schema.
- `src/main/java/org/example/equipmentlending/`: Java application code.
- `src/main/resources/`: application resources.
- `src/test/java/org/example/equipmentlending/`: executable test classes.
- `run-tests.ps1`: compiles and runs the test classes, stopping on failure.

## Development and tests

Use JDK 25, Maven, and MySQL. The existing local setup uses MySQL 8.4. Adjust the Maven path in `run-tests.ps1` for your machine. Prepare a separate test database from `database/schema.sql` and give the application account the needed SELECT, INSERT, UPDATE, and DELETE privileges.

Configure these variables in the same PowerShell session used to run tests:

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/equipment_lending_schema_test?sslMode=REQUIRED"
$env:DB_USERNAME = "equipment_app"
$dbCredential = Get-Credential -UserName $env:DB_USERNAME -Message "Enter the equipment_app MySQL password"
$env:DB_PASSWORD = $dbCredential.GetNetworkCredential().Password
Remove-Variable dbCredential
```

Run from the project root:

```powershell
.\run-tests.ps1
```

These tests use `main` methods; `mvn test` alone does not run their assertions. The runner's test list uses simple class names, such as `JdbcLoanReturnServiceTest`, because it adds the package prefix itself. JDBC tests create temporary records and roll them back or clean them up; use the separate test database.

The runner disables Connector/J's abandoned-connection cleanup thread for these explicitly managed test connections. Recurring missing-class/build-output failures have recovered after clean rebuilding; the root cause remains unconfirmed. An exec:java-only invocation does not compile changed source. A separate duplicate-package-name runner error was corrected. Tests must finish successfully before a full-suite pass is claimed.

