# V5 — Staff productivity

Apply over V4 by extracting at the project root. Four Java files are replaced; no new dependencies or schema migrations. Keep the saved V4 commit. Launch through Maven as usual (omit clean if an old packaged executable is locked).

- Compact dashboard cards and forms, tighter navigation, adaptive record page size and auto-fit columns. Scrolling remains a fallback for small windows and long results.
- Record actions open fresh existing operation forms with the appropriate ID prefilled; no operation is submitted automatically. Existing form contents require confirmation before replacement. Student history uses an exact student-ID filter.
- Search all (Ctrl+F) checks the five record categories and opens matching records in the browser. Ctrl+0 dashboard, Ctrl+1 registration, Ctrl+2 return, Ctrl+3 records.
- Tables sort the current page, highlight statuses, and expose full cell content in tooltips and record details. Export page saves the currently displayed filtered page, not the entire database. CSV values are quoted and formula-like values are neutralized.
- Existing validation, confirmation dialogs, operation feedback, and transactional services remain in place.

Verification: compiled using Java 21 and existing temporary dependency substitutes; simulated JDBC smoke test passed for records, read-only model, type/status selection, theme and existing navigation. Real Java 25/FlatLaf rendering, all new actions, global search, CSV output and database operations need local verification. No installer changes. Administration, authentication, permissions and full reports remain future work.
