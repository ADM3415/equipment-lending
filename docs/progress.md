# Progress ledger

Snapshot: 4 December 2026 â€” final tested staff UI milestone.

Evidence: implementation reviewed in conversation, supplied test output, and the user's latest confirmation that the full suite passes. The user reports the current 15-class custom runner passed; the Maven log separately shows 15 compiled test sources but zero executed Surefire tests. This documentation update is not a new execution of the suite or a fresh audit of every source file.

## Milestones

| Area | Status |
| --- | --- |
| Java models and JDBC repositories | Implemented and tested |
| Schema recreation in equipment_lending_schema_test | Completed and tested |
| Registration | Eligibility, limits, duplicate rejection, rollback, concurrency tested |
| Returns | Dates, authorization, late fees, preservation, rollback, concurrency tested |
| Damage | All three non-GOOD conditions; description validation; unavailable for lending; no damage fee |
| Repair declaration | Implemented; state/missing-staff/history/rollback/concurrency tests pass |
| Charge/payment persistence | Generated IDs, partial/full payment, duplicate/stale/altered history checks |
| Payment service | Implemented; partial/full, overpayment, paid-charge, missing-staff, rollback and concurrency tests pass |
| Money validation | Both constructors of Payment/StudentCharge validate limits/precision; service precision rejection tested |
| Invoice dispatch | Failed attempts/resends/concurrency; successful-send persistence failure classified as uncertain |
| Transactional loss reporting | Implemented and tested: a staff loss report closes the loan as `CLOSED_LOST`, marks the item `LOST`, and applies late fees through the report date. |
| Invoice creation integration | Implemented; repeat and concurrency tests present |
| Staff UI | Single-window V5 plus final polish; all ten UI regression checks reported passed |
| Authentication and permissions | Excluded from current release scope |
| Documentation / draw.io | Refreshed for this milestone |

## Return and repair coverage

- On-time and due-date returns create no charge; three days late creates one unpaid 15.00 MAD fee with a generated ID.
- Another student, return before borrowing, and repeated return are rejected without changes.
- Staff and teacher returners are stored separately from borrower and processing staff.
- Failed item save rolls back return/fee; concurrent returns produce one success, one rejection, one fee.
- Every non-GOOD condition is checked on the due date and three days late. Details survive; returned item is physically IN_STOCK but unavailable; only the ordinary late fee is generated.
- Null/blank damage descriptions are rejected. Re-registration of damaged items is rejected.
- Repair makes an IN_STOCK damaged item GOOD while preserving historical return details.
- Repair rejects ON_LOAN, LOST, already-GOOD, and missing staff. Injected write failure rolls back repair; competing repairs produce one success and one rejection.
- Repair processing staff is validated but no persistent repair audit event is recorded.

## Loss-reporting coverage

- On the due date: the caller received a `CLOSED_LOST` loan. A fresh connection confirmed that the loan was `CLOSED_LOST`, the item was `LOST`, and no charge existed.
- Three days late: exactly one unpaid `LATE_FEE` of 15.00 MAD was stored. No replacement charge was created.
- A second report with a different date and description was rejected. The original loss details and fee were preserved.
- A report dated before borrowing and a report with a nonexistent processing staff ID were each rejected. The loan stayed `ACTIVE`, the item stayed `ON_LOAN`, and no charge was saved.
- An injected item-save failure occurred after the loan and fee writes. Both writes rolled back, and the item remained `ON_LOAN`.
- A return and a loss report competed for the same loan. Both workers reached the student-lock step. In the observed run, the loss report won: the stored loan and item agreed with that outcome, and exactly one unpaid 15.00 MAD fee remained.

## Payment and money coverage

- 5.00 MAD paid against 15.00: one generated payment, 10.00 remaining, unpaid; date/receipt/processor restored.
- Further 11.00 overpayment rejected without mutation.
- Further 10.00 completes charge: two distinct payment IDs, 15.00 paid, zero remaining.
- Extra payment on a paid charge rejected.
- Missing processing staff on fresh charge rejected; no payments created.
- Commit failure injected after payment insertion but before the real commit: rollback removes payment and restores unpaid state. Stored is_paid is checked directly.
- Two simultaneous-start requests for 10.00 against 15.00: one success, one overpayment rejection, one payment, 5.00 remaining.
- Both constructors of Payment and StudentCharge accept 0.01, 5, 5.00, 5.000, and 9999999999.99; normalize accepted values to scale 2 without rounding.
- Null, zero, negative, fractional-centime, and above-maximum amounts are rejected.
- Service-level 5.001 payment rejected with no database changes.
- Maximum-value acceptance is a constructor test; a database round-trip at the maximum was not established by these tests.

## Invoice delivery behavior

Failed sends persist attempts where possible; failed resends preserve previous success. Sender failure plus saving failure throws the original saving failure with the sender failure suppressed. Successful sending followed by save/commit failure raises InvoiceDeliveryUncertainException.

The successful-send/failed-commit test deliberately fails before the real commit. It does not establish behavior for an unknown server commit outcome. Database rollback cannot retract an email; exactly-once delivery is not guaranteed. Reconciliation/user-facing retry policy remains open.

## Test runner

The earlier 14 main-method classes are LoanRestoreTest, EmailTest, DatabaseConnectionTest, JdbcItemRepositoryTest, JdbcStudentRepositoryTest, JdbcStaffRepositoryTest, JdbcTeacherRepositoryTest, JdbcLoanRepositoryTest, JdbcChargeRepositoryTest, JdbcInvoiceRepositoryTest, JdbcInvoiceDispatcherTest, JdbcLoanRegistrationServiceTest, JdbcLoanReturnServiceTest, and JdbcPaymentServiceTest. The current runner adds JdbcInvoiceCreationServiceTest (15 total).

Run `.\scripts\run-tests.ps1` after configuring DB_URL, DB_USERNAME, and DB_PASSWORD in the same PowerShell session. The list uses simple names; the runner adds the package. `mvn test` alone does not execute these main-method assertions. `exec:java` alone does not compile source edits.

Concurrency start gates coordinate tasks but do not guarantee simultaneous arrival at the row lock. These are targeted regression cases, not proof of every possible interleaving.

## Known issues and open decisions

1. Recurring missing-class/build-output errors recover after a clean rebuild; root cause unconfirmed. At one failure source and class files both existed. Investigate classpath/output accessibility and concurrent builds if it returns; do not attribute it to Drive or the IDE without evidence.
2. Loss reporting is implemented. The open policy question is whether a lost item should incur a separate replacement charge and, if so, how to price it. The current workflow creates no automatic replacement charge.
3. Automatic invoice creation policy and uncertain-delivery reconciliation remain open.
4. Authentication/permissions are excluded from this release; repair audit attribution remains an open policy. Visual modernization and history/location browsing are implemented.
5. Cross-workflow lock ordering and payment-versus-borrowing consistency need consideration when extending workflows.
6. Receipt uniqueness/idempotency and a smaller monetary business cap are not established requirements. The current maximum follows DECIMAL(12,2).

## December 4 milestone â€” final UI

## Staff interface

The Java Swing entry point is `org.example.equipmentlending.ui.StaffDashboard`. It provides six embedded workflow panels:

| Panel factory class | Inputs / action | Backend |
| --- | --- | --- |
| StaffLoanRegistrationWindow | Loan, student, item and staff IDs; borrowing date | JdbcLoanRegistrationService.registerLoan |
| StaffLoanReturnWindow | Loan ID, returner type and ID, processing staff ID, date, condition, description | JdbcLoanReturnService.returnLoan |
| StaffLoanLossWindow | Loan ID, processing staff ID, report date, description | JdbcLoanLossService.reportLoss |
| StaffItemRepairWindow | Item ID and processing staff ID | JdbcItemRepairService.markAsRepaired |
| StaffPaymentWindow | Charge ID, amount, date, receipt reference, processing staff ID | JdbcPaymentService.recordPayment |
| StaffInvoiceWindow | Charge ID; create/view and send/resend | JdbcInvoiceCreationService, JdbcInvoiceDispatcher, JdbcInvoiceRepository (refresh) |

The entry point `org.example.equipmentlending.ui.StaffDashboard` creates one `JFrame` on the Swing event dispatch thread. A persistent sidebar and `CardLayout` switch between the overview, six operation panels and `StaffRecordsPanel`. The six legacy `*Window` class names are retained, but their `createPanel()` methods now return embedded `JPanel` instances, not independent windows. Pages are created lazily and normally retain form state. Contextual actions may replace an existing form after confirmation; prefill does not submit an operation. `SwingWorker` handles JDBC/SMTP work off the event dispatch thread; busy operation panels disable navigation, theme switching and closing while work is pending. Services retain business validation and transaction ownership. Staff IDs are supplied manually, not authenticated.

`StaffUiTheme` centralizes FlatLaf styling, light/dark palettes, local theme preferences, adaptive layouts, status feedback and multiline input styling. `StaffFieldTools` provides searchable ID selectors and calendar inputs. `JdbcStaffReadRepository` supplies parameterized read-only searches (up to 100 matches) and dashboard counts: active loans, GOOD/IN_STOCK equipment, active loans with due date before today, and unpaid charges. `JdbcStaffRecordsRepository` supplies paged read-only projections for equipment, loans, students, charges and invoices; `StaffRecordsPanel` displays filters, sortable current-page columns, record details and CSV export of the current displayed page only. Global search identifies matching record categories and opens the selected category with the search term. Contextual actions open eligible operation forms with IDs filled, or filter loan history by student; all writes still require the normal service validation. Scrolling remains available when content cannot fit. Keyboard shortcuts: Ctrl+F search, Ctrl+0 dashboard, Ctrl+1 registration, Ctrl+2 returns, Ctrl+3 records.

Invoice creation returns an existing invoice unchanged when the charge already has one. The invoice window confirms send/resend, uses `EmailInvoiceSender`, refreshes persisted details after successful dispatch, and requires a reload after a failed or uncertain dispatch. Changing the charge ID clears the selection. A failed refresh is distinct from a failed send. A failed resend preserves prior successful-send state; the last-attempt timestamp may change. Payment recording confirms the amount and receipt and clears those fields on success to reduce accidental repetition; it does not process money externally.

Evidence: the uploaded source contains all seven UI classes and the runner lists 15 test classes. The user confirms all general UI workflows work and have been tested. Earlier conversation records successful simulated invoice dispatch, persisted timestamps, failed-resend behavior, automatic refresh and real SMTP sending after replacing rejected credentials. The archive does not contain test sources or execution logs; this documentation review did not independently compile or run the suite.

## Final regression evidence â€” 4 December 2026

- Final multiline-input fix committed as `031bf8a` on `feature/ui-redesign` and pushed, as shown in the supplied terminal log.
- Maven compiled 15 test source files, but Surefire reported zero tests. The custom `scripts/run-tests.ps1` was then executed; the user reported all tests passed. Individual runner output was not supplied for this final run.
- The user explicitly reported PASS for all ten UI regression checks:

| Check | Result |
| --- | --- |
| Register a loan | PASS (user-reported) |
| Return equipment | PASS (user-reported) |
| Report a loss | PASS (user-reported) |
| Declare a repair | PASS (user-reported) |
| Record a payment | PASS (user-reported) |
| Create and send an invoice | PASS (user-reported) |
| Search and browse records | PASS (user-reported) |
| Contextual actions and automatic ID filling | PASS (user-reported) |
| Global search and CSV export | PASS (user-reported) |
| Light/dark mode and window resizing | PASS (user-reported) |

The supplied Maven launch log also shows SwingWorker pool threads lingering after shutdown, despite BUILD SUCCESS. This is a known shutdown warning, not a failed regression check. The old packaged executable under target caused Maven clean failures; ordinary compile worked. Packaging should remain separate from compilation outputs. Neither issue is claimed resolved by this documentation update.

## Next steps (existing agreed scope only)

1. Review and commit the final documentation and diagrams.
2. User manual.
3. Resume the postponed Windows installer/distribution work and final submission.

No additional application features are planned for this release. Authentication, administrative CRUD, activity history and advanced reporting are excluded. Unresolved business policies above are retained as limitations, not new implementation objectives.

