# Working requirements

Updated: 2 December 2026. These are project working rules and user clarifications, not a final client sign-off. Implementation and test status are tracked separately in progress.md.

## Loans and access

- Staff record loans and returns and consult loan history and item location.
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

- Loss is reported separately from physical return; retain the missing item's record.
- Loss reporting records processing staff, report date, and a nonblank description. The report date must not precede borrowing.
- Working late-fee rate: 5.00 MAD per calendar day after the due date, never negative; returning exactly on the due date incurs no late fee.
- Stop late-fee accumulation on closure. For a loss workflow, the working cutoff is the loss-report date; transactional implementation and tests remain.
- LOSS charge pricing and whether/how such a charge is created remain undecided. Do not invent a replacement-cost formula.
- ChargeType.DAMAGE remains in the existing model/schema but is not a requirement to generate damage charges.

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
- Email delivery is external to the database transaction. Successful sending followed by save/commit failure cannot retract the email. InvoiceDeliveryUncertainException identifies this outcome; a test injects failure before actual commit and verifies rollback and propagation. User-facing retry/reconciliation remains to be defined. A sender failure plus a persistence failure preserves the persistence failure with the send failure suppressed.
- No exactly-once email-delivery guarantee is currently provided.

## Open decisions

- Loss-charge pricing and creation rules.
- Invoice creation timing, delivery semantics, and reconciliation after commit failure.
- Application permissions and final user interface.
- Persisted repair-declaration audit details (the service and state preconditions are implemented).
- Whether a smaller money business maximum is needed; precision and storage-limit validation are implemented.
- Whether any maximum number of charges per loan is required; the earlier maximum-three idea is not a validated invariant.

