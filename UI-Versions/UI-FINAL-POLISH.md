# Final visual polish (requires V5)

Replace the three Java files at their existing paths. No schema, service, repository, dependency or packaging changes. Commit the tested V5 checkpoint first. Compile and launch with your existing Maven command (omit clean if the previous packaged executable is locked).

Changes: compact sidebar, themed search button, smaller heading and controls, dashboard cards with horizontal icon/text arrangement, responsive statistic grid, narrower scrollbar fallback, shorter date labels (ISO input unchanged), compact records toolbar and table, preserved result borders after theme switches. Minimum window size raised to 1000×650 where supported by display; smaller screens retain scrolling as a fallback.

Checks: Java 21 compilation against previously compiled V5 classes and substitute FlatLaf/email dependencies; simulated JDBC records/type/status/theme test; dashboard/sidebar no vertical scrollbar at 1200×760 in virtual display; navigation to all pages. Real Windows/FlatLaf rendering, MySQL and email operations require local regression testing.

Deferred by scope: administration, authentication/permissions, activity reporting. Do not deploy to untrusted users without access controls. Installer work remains postponed until the application is verified.
