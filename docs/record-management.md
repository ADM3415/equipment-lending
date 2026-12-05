# Record management and initial data — v0.3.2 candidate

## Install the patch
Apply to the tested 0.3.1 source tree. Close the application, extract the ZIP into the project root, and launch StaffDashboard using the existing Maven command. The patch adds two classes and updates the dashboard and setup wizard. No existing transaction services, schema, icon, or packaging script are changed.

## Manage Records
Choose Students, Staff, Teachers or Equipment. Use Add record, or select an existing row and Edit selected. IDs are positive integers and immutable after creation. Student activation is editable. Equipment is added as GOOD and IN_STOCK; only its name and storage location are editable. Type stays fixed and existing return/repair/loss services control condition and availability. Member rows and subtype rows are written in one transaction. No deletion action is provided. This is a trusted staff application without user authentication.

## Import CSV
Use CSV template to save a blank template or copy one from docs/csv-templates. Save UTF-8 comma-separated text, not XLSX. The header must match exactly. Example rows (fictional):

- Students: `101,Example Student,student@example.invalid,true`
- Staff: `201,Example Staff`
- Teachers: `301,Example Teacher`
- Equipment: `401,Example Laptop,LAPTOP,Room A`

Equipment type: LAPTOP, CAMERA or PROJECTOR. Active: true or false. Names and locations: 1–150 characters; student email: at most 254 characters. Quote values containing commas or quotes and double embedded quotes. Multiline fields are unsupported. Limits: 5 MB and 10,000 rows per file. Each import is insert-only and all-or-nothing, with duplicate IDs/emails rejected. Separate category imports are separate transactions. Existing records are never overwritten by import. Manual edits require explicit selection and confirmation.

## First-launch setup
After successful database verification and configuration storage, choose Import CSV / add records, Load fictional demo records, or Finish without adding records. Demo loading checks all nine tables are empty and inserts five fictional records in one transaction. It is not intended for shared production databases; run initial data setup exclusively. Demo IDs: staff 900001, teacher 900002, student 900003, laptop 900004, projector 900005. The fictional email must be replaced before testing email delivery. Existing setup shortcut and branding behavior is retained.

## Verification before packaging
Use a dedicated test database. Check manual add and edit for each category, student deactivate/reactivate, duplicate rejection, successful CSV import and rollback when a later row conflicts, and demo population in a separate empty setup database. Confirm a new loan can use the new staff, student and item, and existing UI and backend regressions still pass. Check that condition/status are not editable through record management. Only then rebuild AppImage and Installer with -Version 0.3.2. The 0.3.1 executable remains unchanged until you rebuild.

## Validation performed in the development sandbox
Seven CSV parser/validation checks passed, and the new panel was constructed successfully in Swing under Xvfb. Full source compilation passed under Java 21 with temporary FlatLaf substitutes, javax.mail in place of Jakarta Mail, and temporary Java 21 constructor compatibility adjustments in two existing models. None of these temporary substitutions are shipped. No real MySQL writes, Windows installer execution or FlatLaf visual regression were performed in the sandbox. Local JDK 25 Maven compilation and database verification remain required.
