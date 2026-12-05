# First-launch setup (Windows)

Apply over the tested final UI. Before building, copy the project's current schema into the application resources (see the instructions below). The original SQL file is not changed. The wizard extracts only the nine CREATE TABLE definitions and executes them in foreign-key order in a newly created database. It refuses to create a database that already exists. Do not use a schema from a different project version.

```powershell
New-Item -ItemType Directory -Force .\src\main\resources\setup | Out-Null
Copy-Item .\database\schema.sql .\src\main\resources\setup\schema.sql -Force
```

MySQL 8.4 must already be installed and running. New local database mode needs a MySQL administrator with CREATE DATABASE, CREATE USER and GRANT rights. It generates a dedicated localhost account, grants SELECT/INSERT/UPDATE/DELETE, and saves only the generated account. Existing database mode expects a provisioned application account; do not enter root for normal application use. Remote connections require TLS hostname/certificate validation. No destructive SQL is executed. A failure during DDL can leave a partial new database/account; inspect it with an administrator before retrying. No real or demo data is inserted. Initial equipment, students and staff must be provisioned separately using the existing database procedures.

Existing DB and SMTP environment variables take precedence by group, so the existing development/test workflow is preserved. To test first launch without changing persistent environment variables, open a separate PowerShell window, remove these five variables from that process only, and launch Maven or the packaged executable from that same window. Do not remove them in your normal test terminal.

```powershell
'DB_URL','DB_USERNAME','DB_PASSWORD','SMTP_USERNAME','SMTP_PASSWORD' | ForEach-Object { Remove-Item "Env:$_" -ErrorAction SilentlyContinue }
& 'C:\tools\apache-maven-3.9.16\bin\mvn.cmd' compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java '-Dexec.mainClass=org.example.equipmentlending.ui.StaffDashboard'
```

To open the wizard again, launch the packaged executable with `--setup` from a session without those variables, or pass `-Dexec.args=--setup` to the Maven command. Settings are stored under `%LOCALAPPDATA%\EquipmentLending\settings.properties`, and passwords are encrypted via Windows DPAPI CurrentUser (not portable to another user or PC). The wizard never stores the setup administrator's password in new-database mode. Gmail configuration is optional; email authentication/delivery must be tested separately. Skipping email disables invoice delivery until configured. Existing database validation verifies table/column access, not full schema constraints or write grants.

Test on a disposable new database name, then restart and confirm saved settings, browse records, and test optional SMTP. Test existing database mode without modifying records. Rebuild the app image and installer only after this works. The wizard does not install MySQL itself; this is a prerequisite.
