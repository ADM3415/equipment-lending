# Course notes

This is a relevant discussion summary, not a verbatim chat export.

- SRP: give each class or function one coherent responsibility.
- DRY: avoid duplicating business rules.
- Encapsulation: control state changes; private fields alone do not prevent sensitive information leaking through output.
- Separate business logic from console or GUI display. Return structured outcomes rather than printing in authentication/domain logic.
- Retry transient failures differently from invalid credentials. Keep retry policy separate.
- Refactoring preserves observable behavior; adding lockout rules changes behavior.
- Test normal paths, invalid input, edge cases, and integration behavior.
- Use cases describe actor goals. Include and extend belong to use-case modeling; class diagrams use associations, dependencies, generalization, and realization.
- An interface declares a contract; implementations can perform the same operation differently.
- Historical relationship counts differ from active-loan constraints.
- Keep payment processing outside this app; record the result.
- Preserve historical return information even after an item's current condition changes.

Learning approach: discuss each design choice, let the learner propose a solution, then review it before implementation.

## UI milestone

- Swing event dispatch thread owns component updates; SwingWorker performs blocking work off that thread.
- Dependency inversion allows simulated and real InvoiceSender implementations without changing dispatch logic.
- UI validation improves feedback but never replaces domain validation.
- DRY: centralize invoice display in selection logic; refresh persisted state rather than reusing stale objects.
- Idempotent invoice creation is distinct from email resend, which has an external side effect.
- Disabling controls reduces duplicate submissions but does not replace database locking.

## Final UI milestone

- Composition and CardLayout: one frame hosts interchangeable panels, while page caching preserves state. Class names do not determine component ownership.
- Centralized visual configuration reduces duplicated styling; explicit borders and theme updates avoid look-and-feel defaults overriding custom components.
- Read-only projections separate search and display from transactional write services. Parameter binding keeps user-entered search terms separate from SQL structure.
- Contextual navigation prefills an operation but does not authorize or execute it; business validation must still run at submission.
- Pagination bounds query results; client-side sorting orders the displayed page, not the entire database. CSV export represents that page, not a full database backup.
- Regression testing checks existing behavior after refactoring. A successful Maven build with zero executed tests is not a test pass; use the existing main-method runner.
