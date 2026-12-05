# Final distribution setup patch

Apply over the verified setup-polish patch. This update changes only SetupWizard.java, adds MySqlPrerequisite.java, and updates Build-WindowsInstaller.ps1. Existing schema, credentials handling, business workflows and branding are unchanged.

## First launch
- Welcome: Check local port 3306. A reachable port is not proof of a valid MySQL connection; the database page verifies actual credentials and schema.
- If no server exists, Install MySQL Server starts an interactive WinGet installation of the highest available 8.4 patch release for Oracle.MySQL. It checks standard installation paths and WinGet inventory before installing; it does not automatically upgrade a detected installation. Windows App Installer, internet and administrator approval may be required. If unavailable or the package requires additional interaction/agreements, use the official download button. No server binary is bundled.
- Follow the official MySQL installer/configurator prompts to configure the local Windows service, port 3306, and set your own root password. The wizard can open the configurator at the standard path; custom paths can be launched via Start. Do not reconfigure existing servers. Choose local-only networking where supported, and avoid opening unnecessary firewall access.
- Next: choose Create a new local database; provide the new database name and administrator credentials. The existing DatabaseSetup code creates the nine tables and a dedicated account without dropping existing tables. Or connect to a provisioned existing database. The administrator password is not saved. A failed initialization may leave a partial database; inspect it before retrying.
- Optional Gmail address and app password; verify actual email delivery separately.
- Configure, Finish and launch. A new database is empty: provision staff, students and equipment before use. The existing app does not include administration interfaces.
- Installer provides optional shortcuts via jpackage --win-shortcut-prompt. Pin the running installed application manually from the Windows taskbar. No silent pinning.

## Build
Close the app. From the project root, run:
```
powershell -ExecutionPolicy Bypass -File .\Build-WindowsInstaller.ps1 -Stage AppImage -Version 0.3.1
```
Test the image, then close it. Run:
```
powershell -ExecutionPolicy Bypass -File .\Build-WindowsInstaller.ps1 -Stage Installer -Version 0.3.1
```
The intended deliverable is dist/windows-package/installer/EquipmentLending-0.3.1.exe. Keep the whole image folder if using the portable app instead. Installer is unsigned. Do not commit generated binaries or passwords.

## Acceptance tests (fresh Windows VM recommended)
1. Install the EXE with shortcut choices; verify application icon and shortcuts.
2. Launch with no saved settings, MySQL, DB or SMTP environment variables. Check the wizard has a taskbar icon and can minimize/restore.
3. Install MySQL from the welcome page, approve UAC, complete MySQL Configurator; check local port. Verify the new database setup, no existing data overwritten, dedicated account and encrypted configuration.
4. Restart the app without terminal or environment variables; verify dashboard connection. Provision disposable records and test all six operations; test actual SMTP if configured.
5. Test existing-server path and missing WinGet fallback. Test cancelled or failed installation; wizard should remain usable.
6. Verify shortcuts and manual taskbar pinning. Test uninstall/reinstall; application removal does not remove MySQL, user settings or database records.

Validation in Linux: setup Java classes compiled using JDK 21; version selection and local TCP probe smoke checks passed. No actual Windows installer, WinGet, MySQL service, DPAPI or clean-machine end-to-end tests executed here. This is guided server installation, not an unattended or offline MySQL deployment. Final acceptance is pending Windows testing.
