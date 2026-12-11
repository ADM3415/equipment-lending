# Changelog

## 0.4.0 — Release candidate

- Permanent QR identities, registry and migrations 005–007.
- Android scanner v0.2.1 with custom launcher icon, USB and Bluetooth scanning, APK deployment and recovery.
- Context-aware scanning across staff workflows; explicit transaction confirmation.
- Individual and batch QR label printing.
- Final installer validation completed successfully.

## 0.3.4 - 2026-12-06

### Added
- Professional HTML invoice emails with plain-text alternatives.
- Live search across record browsers and equipment, loan and member selectors.
- Automatic clearing when starting a new record selection.
- Integrated email settings with Gmail authentication testing.
- Email authentication validation during initial setup.
- Direct access to email settings after authentication failures.
- Legacy invoice ID migration instructions.

### Improved
- Centered table headers and record values.
- Search responsiveness and prevention of outdated search results.
- Email configuration recovery and credential management.

### Fixed
- Invoice creation failures in legacy databases missing automatic invoice IDs.
- Invalid email credentials can now be corrected from the application.

### Security
- Passwords remain protected using Windows DPAPI.
- Email credentials are tested before saving.

### Known limitations
- Independent clean-machine installation remains unverified.
- Database configuration editing is deferred.
- Existing databases may require manual administrator-led migrations.


## 0.3.3 — 2026-12-05

### Changed
- MySQL generates loan IDs; JDBC retrieves the assigned identifier after insertion.
- Loan registration no longer requires a manually entered loan ID.
- Fresh-install schema supports generated loan IDs; existing installations require the one-time migration `database/migrations/003_auto_loan_ids.sql`.
- Existing generated charge, invoice and payment identifiers are unchanged.
- Repository documentation, build scripts and release packaging are organized into dedicated folders.

### Verification
- All 15 existing regression test classes and `GeneratedLoanIdTest` passed locally.
- Test database migration preserved four loans without orphan charges; main database migration succeeded.
- Final UI verification and local installer verification passed, as reported by the developer.

### Known limitations
- Independent clean-machine installation remains unverified.
- Existing databases require manual administrator-led migration.
- Illustrated manual is an earlier edition; current quick-start instructions supersede affected portions.

## 0.3.2

- Added Manage Records for students, staff, teachers and equipment.
- Added CSV templates, transactional insert-only imports and optional demo data during setup.

## 0.3.1

- Improved first-launch setup and MySQL configuration guidance.
- Added Windows installer improvements, branding and shortcut support.

## 0.3.0

- Initial Windows installer release of the single-window staff application.
- Six operational workflows, dashboard and record browsing.

Earlier entries summarize the local release sequence; exact release dates are not recorded here.
