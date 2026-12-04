# Class design and responsibilities

Updated: 4 December 2026. This inventory distinguishes implemented responsibilities from planned work. `docs/diagrams/Loan.drawio` shows use cases, selected class relationships, JDBC transactions, and the loan lifecycle for returns and loss reports. The diagram does not list every method.

| Package | Type/group | Responsibility and status |
| --- | --- | --- |
| model | Member, Student, Staff, Teacher | Member identity/type and student enrollment state; implemented |
| model | Item | Identity, location, status, condition, and availability; available only when GOOD and IN_STOCK |
| model | Loan | Loan dates, borrower, staff attribution, return/loss transitions, and restoration validation |
| model | StudentCharge | Charge details, recorded payments, remaining balance, and paid state |
| model | Payment | External-payment amount, date, receipt, processing staff, and generated/restored ID |
| model | Invoice | Charge reference, issue date, sent state, and last send-attempt timestamp |
| database | ConnectionFactory | Open JDBC connections using environment configuration |
| repository | Repository interfaces and JDBC implementations | Persist/restore models and relationships using a supplied connection |
| service | LoanRegistrationService | Check borrower eligibility and register loan/item changes |
| service | JdbcLoanRegistrationService | Own the registration transaction and acquire borrower/item locks |
| service | LoanReturnService | Apply domain return transitions, create late fee if needed, and save loan/item/charge changes |
| service | JdbcLoanReturnService | Validate IDs, resolve returner and processor, lock records, and commit or roll back the return |
| service | InvoiceService, InvoiceSendException, InvoiceDeliveryUncertainException | Record attempt/send outcome; distinguish send failure from successful sending followed by persistence failure |
| service | JdbcInvoiceDispatcher | Load/lock invoice and manage dispatch persistence transaction |
| notification | InvoiceSender, EmailInvoiceSender | Sending contract and email implementation |
| service | JdbcItemRepairService | Validate staff, lock item, mark repaired, save and commit; rollback on failure |
| service | JdbcPaymentService | Validate staff, lock charge before loading, add/save payment and commit; rollback on failure |
| repository | JdbcRowLocks | Acquire student, item, loan, charge and invoice row locks using the connection supplied by the service. When locking a loan, verify that it still references the expected student and item. |
| service | LoanLossService | Apply loss rules to an active loan and its on-loan item. Save the loan and item changes and create a late fee when the report date is after the due date. |
| service | JdbcLoanLossService | Validate inputs, resolve the processing staff member, acquire locks, and invoke LoanLossService. Commit before returning the updated loan; roll back on failure. |
| service | JdbcInvoiceCreationService | Lock charge, return existing invoice or create and commit one new invoice |
| ui | StaffDashboard and six workflow panel factories | Navigation, input validation, asynchronous service calls and result display |

| ui | StaffUiTheme | Shared FlatLaf styles, theme preferences, adaptive layouts, form busy state and prefill helpers |
| ui | StaffFieldTools | Reusable lookup dialogs and date inputs |
| ui | StaffRecordsPanel | Read-only record browser, table filters, pagination, contextual action callback and CSV export |
| repository | JdbcStaffReadRepository | Parameterized lookup projections and overview counts |
| repository | JdbcStaffRecordsRepository | Parameterized paged record projections and student-specific loan history |

## Domain validation and persistence

Loan.markAsReturned validates the active state, authorized returner, required fields, return date, and a nonblank description for non-GOOD conditions. The service invokes this method; it need not duplicate every domain validation. Dedicated damage-description integration tests pass.

Item.markAsReturned updates the current condition and sets IN_STOCK. A damaged item may be physically in stock but remains unavailable because isAvailable also requires GOOD. Item.markAsRepaired requires IN_STOCK and non-GOOD condition, then changes condition to GOOD. The JDBC repair service preserves historical return condition/description; it does not persist repair audit attribution.

StudentCharge and Payment use nullable Integer IDs for new records and assigned IDs for persisted/restored records. Rollback does not automatically erase an assigned ID in an in-memory object; stale IDs are rejected by repository checks. Partial and full payments are supported. Existing stored-payment checks cover ownership, identity, and immutable details; JdbcPaymentService locks the charge before loading its payment history and checks the updated remaining balance under that lock.

A loss report closes the loan as `CLOSED_LOST` and marks the item `LOST`. The loan records the processing staff, loss-report date, and description. The description is stored in `returnDescription`, which is shared by both closure paths; a loss does not populate `returnDate`, `returnedBy`, or `returnCondition`. The ordinary late fee is 5.00 MAD per calendar day after the due date through the report date. No automatic replacement charge is created.

## Transactions and lock ordering

JDBC workflow services own a connection and transaction. Collaborating repositories use that same connection. Saving workflows require caller-managed transactions; errors must roll back and propagate, with rollback failures preserved as suppressed exceptions.

The return wrapper uses READ_COMMITTED, initially reads student/item references, then locks student, item, and loan in that order. The loan lock rechecks its student/item references before proceeding. Registration locks student then item. Future workflows must consider this ordering to avoid conflicting lock sequences.

Invoice dispatch locks the invoice before loading/sending. Sending is an external effect: a later commit failure cannot undo it. Successful sending followed by save/commit failure raises InvoiceDeliveryUncertainException. If sending itself fails and saving the attempt also fails, the save exception remains primary with the send exception suppressed. Locking serializes participating dispatches but is not an exactly-once delivery mechanism.

Repair locks the item before loading/mutating it. Payment locks the charge before loading payment history. Both use READ_COMMITTED and a caller-owned transaction. Current payment concurrency tests coordinate starts; they do not prove every interleaving or all cross-workflow consistency.

Return and loss reporting both use `READ_COMMITTED`. They first read the borrower and item IDs to identify the rows to lock, then acquire locks in the same order: student → item → loan. The loan lock rechecks both references. The domain service then loads the loan under those locks before deciding whether it can still be closed. This matters when a return and a loss report compete for the same active loan: the second operation must see the closure committed by the first. Registration uses the same student → item order; repair needs only the item lock.

## Enums

- MemberType: STUDENT, STAFF, TEACHER
- ItemType: LAPTOP, CAMERA, PROJECTOR
- ItemCondition: GOOD, PHYSICAL_DAMAGE, SOFTWARE_ISSUE, UNSPECIFIED_DAMAGE
- ItemStatus: IN_STOCK, ON_LOAN, LOST
- LoanStatus: ACTIVE, RETURNED, CLOSED_LOST
- ChargeType: `LATE_FEE`, `DAMAGE`, `LOSS`. A damaged return or loss report may create an ordinary `LATE_FEE` when overdue. Neither workflow automatically creates a `DAMAGE` or `LOSS` charge. Replacement pricing remains undecided.

## Relationships and identifiers

A student/item can have many historical loans; active-loan limits are separate constraints. A loan has one registering staff member and optional closure attribution until closed. Actual returner and processing staff are distinct roles. A charge belongs to one loan, can have multiple payments, and can have at most one invoice.

Student/staff/teacher table IDs are distinct from the internal members.id. returned_by_id references that internal member ID; repository conversion resolves the appropriate role object. The return service accepts a member type plus the corresponding role-table ID.

Use BigDecimal for money, LocalDate for calendar dates, and LocalDateTime for send-attempt timestamps. Both Payment and StudentCharge constructors enforce positive amounts <= 9,999,999,999.99 MAD, reject fractional centimes, and normalize to scale 2 with RoundingMode.UNNECESSARY. Trailing zeros such as 5.000 are accepted. Interface implementations use realization arrows in UML; persistent collaborators are associations, whereas parameter-only use may be a dependency. Avoid duplicating association fields in diagrams.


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

Invoice creation uses READ_COMMITTED and locks the charge before checking for an existing invoice. Payment uses the same charge lock before reading payment history. The UI does not own write transactions.
