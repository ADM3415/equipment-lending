# Staff UI visual upgrade

Based on the December 4 source ZIP. Copy `src/main/java/.../ui` files into the matching project folder. Merge the FlatLaf dependency into your current `pom.xml` if you have modified it since the ZIP; otherwise replace it with this one. No database, service, repository, model or notification classes are included or changed.

The theme is initialized once before Swing controls are created. Dashboard cards retain the six original navigation callbacks. Each operation retains its original controls and listeners; the shared theme only rearranges the existing components. The dashboard and each workflow still open as separate windows.

Run the existing Maven launch command in the terminal containing the database and SMTP environment variables. Check all six windows, invalid inputs, enabled/disabled states, one-window behavior, successful operations on the test schema, and invoice create/send/reload behavior. Use test recipients for SMTP. Verify that the layouts fit your screen at your Windows display scaling.

Dependency retrieval and live database/SMTP tests were not available in the preparation environment. Review and test locally before committing.
