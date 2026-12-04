# Working requirements

Updated: 4 December 2026. These are working project rules, not final client sign-off. Implementation and test evidence are tracked separately in [the progress ledger](progress.md).
## Loans and access

- Staff record loans and returns, report lost equipment, and consult loan history and item location.
- Teacher access to the application and precise permissions remain to be confirmed. Permission to physically return an item does not grant application access.
- Only active students may borrow. A student may have at most two active loans; an item may have at most one active loan.
- The working loan period is seven calendar days, without renewals in the first version.
- Overdue loans or unpaid charges block new borrowing.
- An item is available only when its condition is GOOD and its status is IN_STOCK. ON_LOAN, LOST, or non-GOOD items are unavailable.
- Track borrower, item, registering staff, borrow date, due date, and closure information.
- The borrowing student, a staff member, or a teacher may physically return the item. Another student may not.
- Track processing staff separately from the actual returner.

## Returns and damage

- Only an active loan may be returned; the item must be on loan. Reject repeat returns.
- The return date must not precede the borrow date.
- Record returner, processing staff, return date, return condition, and description as historical evidence.
- Conditions are GOOD, PHYSICAL_DAMAGE, SOFTWARE_ISSUE, and UNSPECIFIED_DAMAGE.
- A non-GOOD return requires a non-null, nonblank description.
- On physical return, the item becomes IN_STOCK and its current condition is updated. IN_STOCK means physically held in stock, not necessarily available to lend.
- All non-GOOD conditions make the item unavailable. No damage assessment, repair-cost calculation, or DAMAGE charge is required in the current scope.
- A damaged return can still incur an ordinary late fee.
- Physical repairs happen outside the application. Staff may declare an IN_STOCK, non-GOOD item fixed; the system changes current condition to GOOD while preserving historical return evidence. Reject ON_LOAN, LOST, already-GOOD, and missing-staff cases. The implemented service validates staff existence but does not persist the declaring staff as an audit event.

## Loss and late fees

- An existing staff member may report an item as lost only while the loan is `ACTIVE` and the item is `ON_LOAN`.
- Record the processing staff member, loss-report date, and a nonblank description. The report date must not precede the borrow date.
- An accepted loss report changes the loan to `CLOSED_LOST` and the item to `LOST`. Retain the item record. A loss is not a physical return: do not record a returner, return date, or return condition.
- For either a return or a loss, charge 5.00 MAD per calendar day after the due date, up to and including the return or loss-report date. Closure on or before the due date incurs no late fee. For example, a loss reported three days late creates one unpaid `LATE_FEE` of 15.00 MAD.
- A loan can be closed only once. If a return and a loss report compete, only one may succeed. A rejected attempt must not overwrite the accepted closure or create another fee.
- The loan, item, and any late fee must be saved together. If a write fails, none of those changes may persist.
- Loss reporting does not automatically create a `LOSS` charge. Whether to charge for replacement, and how to calculate that amount, remain open decisions.

## Charges and payment recording

- Charges have a type, positive amount, description, associated loan, and payment status.
- Actual payment happens outside the application. Record its amount, date, receipt reference, and processing staff.
- The implemented model supports partial and full payments. Reject overpayment, payments on fully paid charges, duplicate payment objects/IDs, and inconsistent persisted payment details.
- Remaining balance is charge amount minus recorded payments; a charge is paid when its recorded payments equal its amount.
- New borrowing remains blocked while any charge is unpaid.
- JdbcPaymentService locks the charge before loading its payment history, adds the payment, saves using the same connection, and commits. Failures roll back. Two competing 10 MAD payments against a 15 MAD charge are tested to produce one success and one overpayment rejection.
- Money uses BigDecimal. Payment and StudentCharge constructors reject null/nonpositive amounts, values above 9,999,999,999.99 MAD, and fractional centimes (for example 5.001). Equivalent trailing-zero representations such as 5.000 are accepted and normalized to scale 2 without rounding. Boundary tests and service-level precision rejection pass. This maximum follows DECIMAL(12,2) storage; a smaller business cap remains an optional decision.

## Invoices and consistency

- An invoice requires a persisted charge. A charge may exist before an invoice is generated; the database permits at most one invoice per charge.
- Record sending attempts and successful-send state. Failed resends preserve previous success. Failed sending must permit retry.
- Loan/item/charge changes within a workflow must commit together or roll back together; report failures rather than false success.
- Email delivery is external to the database transaction. Successful sending followed by save/commit failure cannot retract the email. InvoiceDeliveryUncertainException identifies this outcome; a test injects failure before actual commit and verifies rollback and propagation. The UI warns of uncertainty and requires a reload before another attempt; a formal reconciliation policy remains to be defined. A sender failure plus a persistence failure preserves the persistence failure with the send failure suppressed.
- No exactly-once email-delivery guarantee is currently provided.

## Staff application requirements

- Provide a dashboard linking registration, return, loss, repair, payment and invoice workflows.
- Accept role-specific IDs, validate input format, show outcomes and prevent repeated submissions while a worker is active.
- Staff explicitly create or view an invoice by charge ID; return the existing invoice without changing issue date or sending history.
- Require confirmation before invoice dispatch and payment recording. Refresh invoice details after successful dispatch and distinguish uncertain delivery from ordinary failure.
- Keep the UI responsive during JDBC and SMTP operations. Use one main window with persistent sidebar navigation and embedded workflow panels; preserve form state during ordinary navigation and prevent navigation or closure during pending write operations.
- Staff identity is currently supplied as an ID; authentication and authorization are not implemented. Loan history and item-location consultation are implemented in Browse Records. The current release is for trusted staff use; authentication, role management, equipment/student administration and advanced reporting are excluded from the agreed scope.

- Provide searchable ID selectors, calendar inputs, live database counts, light/dark themes and adaptive layouts with scrolling only as needed.
- Allow read-only browsing of equipment, loan history, students, charges and invoices, with search, status filters, pagination, current-page sorting and record details.
- Provide global search across record categories, contextual form prefilling without automatic submission, student-specific history and current-page CSV export. Service validation remains authoritative.

## Open decisions

- Whether a replacement charge should be created for lost equipment and, if so, how it should be priced.
- Whether automatic invoice creation should ever be added; current creation is explicitly requested by staff.
- How staff should reconcile an invoice when the email may have been delivered but its status could not be saved or committed.
- Authentication and application permissions are outside the current release scope.
- Persisted repair-declaration audit details (the service and state preconditions are implemented).
- Whether a smaller money business maximum is needed; precision and storage-limit validation are implemented.
- Whether any maximum number of charges per loan is required; the earlier maximum-three idea is not a validated invariant.

