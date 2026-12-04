# Staff workspace V3 — usability and read-only queries

Apply on the `feature/ui-redesign` branch after committing the working V2. Extract into the project root. The archive contains nine UI source files and one new read-only repository. It does not replace the POM, schema, existing repositories, services or models. Requires the existing FlatLaf dependency and Java version already configured in the V2 project.

## Changes
- `StaffFieldTools`: modal search dialogs (ID/name/details, maximum 100 rows), calendar with month navigation and Today. Both populate the original fields, keeping existing validation and service calls. Search runs in a SwingWorker.
- `JdbcStaffReadRepository`: parameterized SELECTs, no writes; available items = GOOD and IN_STOCK, active/overdue loans = ACTIVE (due date strictly before today for overdue), unpaid charges = is_paid FALSE. Filters are convenience only; services remain authoritative. Queries checked against the supplied repository source, not a live MySQL schema.
- `StaffDashboard`: real database count tiles, refresh when opening overview or pressing Refresh, explicit unavailable state instead of invented zero counts, light/dark toggle.
- `StaffUiTheme`: persisted theme preference using Java Preferences (session-only if access is restricted), color-coded feedback, adaptive stacked forms for narrow windows, reset with confirmation. Reset clears inputs and displayed result only; it does not undo database changes.
- Return/loss descriptions are multiline. Changing returner type clears the previous returner ID to prevent mismatched selection. Loan ID for a new registration remains manually entered, since the existing service requires one.
- Operation summaries retain the existing line-by-line result details with a new status heading. No new financial or authentication policies.

## Launch (PowerShell)
Use the existing terminal with database and SMTP environment variables configured. For testing use the test database.

```powershell
& "C:\tools\apache-maven-3.9.16\bin\mvn.cmd" clean compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=org.example.equipmentlending.ui.StaffDashboard" "-Dcom.mysql.cj.disableAbandonedConnectionCleanup=true"
```

## Acceptance checks
1. Compare all four dashboard counts with the test database. Refresh after an operation; verify missing database connection shows unavailable rather than zero.
2. Register loan: search active student, available item and staff; select a date; verify manually entering IDs still works. New loan ID stays manual.
3. Return/loss: search active loan, confirm matching returner type search, staff search, calendar, multiline description; check invalid data and cancellation. Repair: search damaged in-stock item.
4. Payment: search unpaid charge; verify amount/receipt validation. Invoices: search any charge, create/view and send only to a controlled test recipient. Changing charge ID/reset must invalidate previously loaded invoice.
5. Toggle theme with partially completed forms, restart to verify preference. Resize, maximize, check overflow and scrolling, test all six pages. Reset with confirmation. Verify search/calendar/reset and navigation are locked while a write or dispatch is pending.
6. Run existing backend tests on the test database and repeat all six end-to-end UI workflows with dedicated test records. Do not use production data for destructive or financial workflow tests.

## Verification limitations
Compiled changed Java source with Java 21 using temporary FlatLaf and email substitutes and the prior Java 21-compatible test backend. Xvfb Swing smoke tests passed all six navigation routes, blank-input validation, state preservation, busy locking, simulated JDBC counts/search, calendar selection, theme switching, reset, and narrow-layout stacking. No substitute classes, compatibility changes, fake database records or test credentials are included. Real FlatLaf rendering, Maven Java 25 compilation, actual MySQL SELECTs, write operations, SMTP dispatch and persisted theme after restart still require local verification.
