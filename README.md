# Equipment Lending

A software engineering learning project for student equipment lending. It covers loan registration, returns, loss reports, repairs, charges, payments, and invoices.

Status updated: 4 December 2026. Core JDBC persistence, loan registration, returns, loss reporting, repair declaration, payment recording, and invoice dispatch are implemented. Invoice creation and the six-workflow Swing staff interface are implemented. The user reports all six UI workflows tested successfully. Authentication/permissions and visual modernization remain pending.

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
- Staff can report an active loan as lost. The loan becomes `CLOSED_LOST` and the item becomes `LOST`. Reporting on the due date creates no charge; reporting three days late creates one unpaid 15.00 MAD late fee.
- Loss-reporting tests cover repeat reports, dates before borrowing, missing processing staff, and rollback after an item-save failure. In a coordinated return-versus-loss test, only one operation succeeded; the stored loan, item, and fee matched the winning operation.

## Current scope and next work

Damage handling records condition and description and makes the item unavailable for lending. It does not create a damage assessment or damage charge. Late fees still apply. Item availability requires both GOOD condition and IN_STOCK status. Loan.markAsReturned already rejects missing or blank descriptions for non-GOOD conditions; dedicated integration tests now pass.

Physical repairs are outside the project. JdbcItemRepairService lets staff declare an IN_STOCK, non-GOOD item fixed without rewriting historical loan records. It validates staff existence but does not persist a repair audit event. For a lost item, late fees are calculated through the loss-report date at 5.00 MAD per overdue calendar day. The system does not automatically create a replacement charge; replacement pricing remains undecided.

Invoice creation is explicit and idempotent by charge: repeat requests return the existing invoice. See [progress](docs/progress.md) for remaining work.

## Staff interface

The Java Swing entry point is `org.example.equipmentlending.ui.StaffDashboard`. It opens six workflow windows:

| Window | Inputs / action | Backend |
| --- | --- | --- |
| StaffLoanRegistrationWindow | Loan, student, item and staff IDs; borrowing date | JdbcLoanRegistrationService.registerLoan |
| StaffLoanReturnWindow | Loan ID, returner type and ID, processing staff ID, date, condition, description | JdbcLoanReturnService.returnLoan |
| StaffLoanLossWindow | Loan ID, processing staff ID, report date, description | JdbcLoanLossService.reportLoss |
| StaffItemRepairWindow | Item ID and processing staff ID | JdbcItemRepairService.markAsRepaired |
| StaffPaymentWindow | Charge ID, amount, date, receipt reference, processing staff ID | JdbcPaymentService.recordPayment |
| StaffInvoiceWindow | Charge ID; create/view and send/resend | JdbcInvoiceCreationService, JdbcInvoiceDispatcher, JdbcInvoiceRepository (refresh) |

Each child window uses `open()`, a static frame reference and `isDisplayable()` to reuse an existing window; closing a child disposes it without closing the dashboard. Swing components are created on the event dispatch thread; `SwingWorker` runs database/email operations in the background and updates the UI on completion. Input controls are disabled during operations. The UI validates input format; services retain business validation and transaction ownership. Staff IDs are entered manually, not derived from an authenticated session. The interface is functional, not a finalized visual design.

Invoice creation returns an existing invoice unchanged when the charge already has one. The invoice window confirms send/resend, uses `EmailInvoiceSender`, refreshes persisted details after successful dispatch, and requires a reload after a failed or uncertain dispatch. Changing the charge ID clears the selection. A failed refresh is distinct from a failed send. A failed resend preserves prior successful-send state; the last-attempt timestamp may change. Payment recording confirms the amount and receipt and clears those fields on success to reduce accidental repetition; it does not process money externally.

## Project layout

- `docs/requirements.md`: current business rules and open decisions.
- `docs/class-design.md`: implemented responsibilities and planned services.
- `docs/progress.md`: verified milestones, pending tests, and next steps.
- `docs/study-notes.md`: software engineering learning notes.
- `docs/diagrams/Loan.drawio`: use cases, class relationships, JDBC transaction boundaries, and the loan lifecycle for returns and loss reports. Updated 4 December 2026 with an additional staff UI architecture page.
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


## Launch the staff dashboard

With database environment variables configured in the same PowerShell session, run from the project root (adjust Maven path if necessary):

```powershell
& "C:\tools\apache-maven-3.9.16\bin\mvn.cmd" clean compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=org.example.equipmentlending.ui.StaffDashboard" "-Dcom.mysql.cj.disableAbandonedConnectionCleanup=true"
```

For real email dispatch, configure `SMTP_USERNAME` and `SMTP_PASSWORD` in that session using a Gmail account and its app password. Never commit credentials. Use a test database and a recipient you control for testing. The sender reads the student's university email and sends the invoice text; SMTP acceptance is not proof of inbox delivery.
