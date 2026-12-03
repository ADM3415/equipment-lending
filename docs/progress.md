# Progress ledger

# Progress ledger

Snapshot: 2 December 2026 — payment and money-validation milestone.

Evidence: implementation reviewed in conversation, supplied test output, and the user's latest confirmation that the full suite passes. All 14 executable test classes are reported passing together. This documentation update is not a new execution of the suite or a fresh audit of every source file.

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
| Invoice creation integration | Pending |
| UI and application permissions | Pending |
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

The 14 main-method classes are LoanRestoreTest, EmailTest, DatabaseConnectionTest, JdbcItemRepositoryTest, JdbcStudentRepositoryTest, JdbcStaffRepositoryTest, JdbcTeacherRepositoryTest, JdbcLoanRepositoryTest, JdbcChargeRepositoryTest, JdbcInvoiceRepositoryTest, JdbcInvoiceDispatcherTest, JdbcLoanRegistrationServiceTest, JdbcLoanReturnServiceTest, and JdbcPaymentServiceTest.

Run `.\run-tests.ps1` after configuring DB_URL, DB_USERNAME, and DB_PASSWORD in the same PowerShell session. The list uses simple names; the runner adds the package. `mvn test` alone does not execute these main-method assertions. `exec:java` alone does not compile source edits.

Concurrency start gates coordinate tasks but do not guarantee simultaneous arrival at the row lock. These are targeted regression cases, not proof of every possible interleaving.

## Known issues and open decisions

1. Recurring missing-class/build-output errors recover after a clean rebuild; root cause unconfirmed. At one failure source and class files both existed. Investigate classpath/output accessibility and concurrent builds if it returns; do not attribute it to Drive or the IDE without evidence.
2. Loss reporting is implemented. The open policy question is whether a lost item should incur a separate replacement charge and, if so, how to price it. The current workflow creates no automatic replacement charge.
3. Invoice creation timing and uncertain-delivery reconciliation remain open.
4. UI, authentication/permissions, and repair audit attribution are incomplete or undecided.
5. Cross-workflow lock ordering and payment-versus-borrowing consistency need consideration when extending workflows.
6. Receipt uniqueness/idempotency and a smaller monetary business cap are not established requirements. The current maximum follows DECIMAL(12,2).

## Next steps

1. Finish aligning `docs/class-design.md` and `docs/requirements.md` with the tested loss workflow, then review and commit the documentation changes.
2. Define what invoice creation should do when a charge already has an invoice: return the existing invoice or reject the request.
3. Implement and test invoice creation for an existing charge. Invoice persistence and dispatch already exist.
4. Address uncertain-delivery reconciliation and UI/permissions as their requirements are defined.

A separate comprehensive handoff records the conversation history. Git commits/pushes are separate from this documentation edit; no commit or push is claimed here.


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
| Transactional loss reporting | Pending; LOSS pricing unresolved |
| Invoice creation integration | Pending |
| UI and application permissions | Pending |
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

The 14 main-method classes are LoanRestoreTest, EmailTest, DatabaseConnectionTest, JdbcItemRepositoryTest, JdbcStudentRepositoryTest, JdbcStaffRepositoryTest, JdbcTeacherRepositoryTest, JdbcLoanRepositoryTest, JdbcChargeRepositoryTest, JdbcInvoiceRepositoryTest, JdbcInvoiceDispatcherTest, JdbcLoanRegistrationServiceTest, JdbcLoanReturnServiceTest, and JdbcPaymentServiceTest.

Run `.\run-tests.ps1` after configuring DB_URL, DB_USERNAME, and DB_PASSWORD in the same PowerShell session. The list uses simple names; the runner adds the package. `mvn test` alone does not execute these main-method assertions. `exec:java` alone does not compile source edits.

Concurrency start gates coordinate tasks but do not guarantee simultaneous arrival at the row lock. These are targeted regression cases, not proof of every possible interleaving.

## Known issues and open decisions

1. Recurring missing-class/build-output errors recover after a clean rebuild; root cause unconfirmed. At one failure source and class files both existed. Investigate classpath/output accessibility and concurrent builds if it returns; do not attribute it to Drive or the IDE without evidence.
2. LOSS amount/creation policy and transactional loss workflow remain open.
3. Invoice creation timing and uncertain-delivery reconciliation remain open.
4. UI, authentication/permissions, and repair audit attribution are incomplete or undecided.
5. Cross-workflow lock ordering and payment-versus-borrowing consistency need consideration when extending workflows.
6. Receipt uniqueness/idempotency and a smaller monetary business cap are not established requirements. The current maximum follows DECIMAL(12,2).

## Next steps

1. Review and commit/push the completed milestone with this documentation refresh.
2. Confirm loss-charge policy and inspect existing loss model methods before implementing the transactional workflow.
3. Implement invoice creation integration and user-facing handling of delivery uncertainty.
4. Complete UI/permissions and reconcile documentation/diagrams as scope advances.

A separate comprehensive handoff records the conversation history. Git commits/pushes are separate from this documentation edit; no commit or push is claimed here.
