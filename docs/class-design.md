# Class design and responsibilities

Updated: 2 December 2026. This inventory distinguishes existing implementation from planned work. Loan.drawio was updated on the same date: use cases, selected class members/relationships, and a separate JDBC services and transactions page. Planned services are marked explicitly; the diagram is not an exhaustive list of every method.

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
| repository | CSV invoice implementation | Earlier teaching/test implementation; JDBC is the database workflow |
| service | JdbcItemRepairService | Validate staff, lock item, mark repaired, save and commit; rollback on failure |
| service | JdbcPaymentService | Validate staff, lock charge before loading, add/save payment and commit; rollback on failure |
| service | Loss reporting and invoice creation integration | Planned or incomplete |

## Domain validation and persistence

Loan.markAsReturned validates the active state, authorized returner, required fields, return date, and a nonblank description for non-GOOD conditions. The service invokes this method; it need not duplicate every domain validation. Dedicated damage-description integration tests pass.

Item.markAsReturned updates the current condition and sets IN_STOCK. A damaged item may be physically in stock but remains unavailable because isAvailable also requires GOOD. Item.markAsRepaired requires IN_STOCK and non-GOOD condition, then changes condition to GOOD. The JDBC repair service preserves historical return condition/description; it does not persist repair audit attribution.

StudentCharge and Payment use nullable Integer IDs for new records and assigned IDs for persisted/restored records. Rollback does not automatically erase an assigned ID in an in-memory object; stale IDs are rejected by repository checks. Partial and full payments are supported. Existing stored-payment checks cover ownership, identity, and immutable details; JdbcPaymentService locks the charge before loading its payment history and checks the updated remaining balance under that lock.

## Transactions and lock ordering

JDBC workflow services own a connection and transaction. Collaborating repositories use that same connection. Saving workflows require caller-managed transactions; errors must roll back and propagate, with rollback failures preserved as suppressed exceptions.

The return wrapper uses READ_COMMITTED, initially reads student/item references, then locks student, item, and loan in that order. The loan lock rechecks its student/item references before proceeding. Registration locks student then item. Future workflows must consider this ordering to avoid conflicting lock sequences.

Invoice dispatch locks the invoice before loading/sending. Sending is an external effect: a later commit failure cannot undo it. Successful sending followed by save/commit failure raises InvoiceDeliveryUncertainException. If sending itself fails and saving the attempt also fails, the save exception remains primary with the send exception suppressed. Locking serializes participating dispatches but is not an exactly-once delivery mechanism.

Repair locks the item before loading/mutating it. Payment locks the charge before loading payment history. Both use READ_COMMITTED and a caller-owned transaction. Current payment concurrency tests coordinate starts; they do not prove every interleaving or all cross-workflow consistency.

## Enums

- MemberType: STUDENT, STAFF, TEACHER
- ItemType: LAPTOP, CAMERA, PROJECTOR
- ItemCondition: GOOD, PHYSICAL_DAMAGE, SOFTWARE_ISSUE, UNSPECIFIED_DAMAGE
- ItemStatus: IN_STOCK, ON_LOAN, LOST
- LoanStatus: ACTIVE, RETURNED, CLOSED_LOST
- ChargeType: LATE_FEE, DAMAGE, LOSS (DAMAGE exists but no automatic damage-charge workflow is required)

## Relationships and identifiers

A student/item can have many historical loans; active-loan limits are separate constraints. A loan has one registering staff member and optional closure attribution until closed. Actual returner and processing staff are distinct roles. A charge belongs to one loan, can have multiple payments, and can have at most one invoice.

Student/staff/teacher table IDs are distinct from the internal members.id. returned_by_id references that internal member ID; repository conversion resolves the appropriate role object. The return service accepts a member type plus the corresponding role-table ID.

Use BigDecimal for money, LocalDate for calendar dates, and LocalDateTime for send-attempt timestamps. Both Payment and StudentCharge constructors enforce positive amounts <= 9,999,999,999.99 MAD, reject fractional centimes, and normalize to scale 2 with RoundingMode.UNNECESSARY. Trailing zeros such as 5.000 are accepted. Interface implementations use realization arrows in UML; persistent collaborators are associations, whereas parameter-only use may be a dependency. Avoid duplicating association fields in diagrams.

