# Staff workspace — single-window UI upgrade

Apply on feature/ui-redesign after saving your first UI upgrade. Extract into the project root, replacing the eight UI classes. No pom.xml changes are needed: retain the existing FlatLaf dependency. No backend files are included.

StaffDashboard owns one JFrame and a CardLayout. Each Staff*Window class now exposes createPanel() instead of open(). The six pages are created lazily and cached, so inputs and results persist across navigation. Date defaults are set when a page is first opened; verify the date for later transactions. The existing primary action button's enabled state controls the busy indicator, sidebar and close guard. Invoice creation, sending and automatic refresh remain connected to the original handlers. Confirmation dialogs are parented to the embedded page. The dashboard uses native Swing buttons and drawn icons; it has no external image resources.

Launch in your existing environment using the usual Maven command. Check navigation and all forms, then run your existing regression tests and test all workflows using your test database. Do not use production data for testing.

Validation performed in the authoring environment: compilation of UI and backend source using JDK 21, with temporary test-only constructor-order adjustments in two backend models for JDK 21 compatibility and stand-ins for unavailable FlatLaf and email dependencies. A virtual-display Swing smoke test passed for all six routes, empty-input validation, retained input state, simulated busy lock/unlock and single JFrame behavior. No test stubs or backend changes are included in this archive. The real FlatLaf appearance, Java 25 Maven build, database writes and email dispatch have not been re-tested here.
