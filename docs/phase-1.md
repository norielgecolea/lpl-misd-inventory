# Phase 1 technical notes

## Layout

```
docker-compose.yml
docker/tomcat/Dockerfile
docker/web/Dockerfile
data/web/templates/default.conf.template
data/web/certs/
frontend/
lpu-asset-inventory-system/          Spring Boot WAR
```

Backend packages live under `org.lpu.nors.codes.asset` and are split by identity, organization, personnel, inventory, assignment, recommendation, audit, and dashboard. Controllers return DTOs. Schema changes belong in Flyway (`src/main/resources/db/migration`). Hibernate validates the schema and does not create it.

## Identifiers and accounts

Major rows use UUID primary keys. Passwords are BCrypt hashes. Roles are `ADMIN` and `ASSET_OFFICER`.

A user account is only a sign-in. A personnel row is an employee, matched by employee ID. Asset officers can read personnel. They cannot create personnel, import a file, run directory sync, or edit a row. Administrators can add a local personnel row for inventory use. Directory and imported rows are marked HR-authoritative and cannot be edited by anyone in this system.

## Assets

Every device is one `assets` row. Category is one of Computer, Monitor, Mouse, Keyboard, AVR, Printer, Speaker, Scanner, or Other. Computer processor, memory, storage, operating system, hostname, and form factor (desktop, AIO, or laptop) are stored in `computer_specifications`. A database trigger rejects a specification on any other category.

`department_id` is the department responsible for the inventory record. Assigning the asset sets that department from the employee's department. An employee without a department cannot take custody. Releasing custody keeps the department already recorded.

Assets are retired, not deleted. A delete trigger rejects `DELETE` on `assets` and `asset_assignments`.

## Assignments

`asset_assignments` is append-only history. A partial unique index allows one row per asset with `released_at` null. Transfer closes the open row and inserts a new one. A trigger rejects changes to the asset, employee, assignment time, or assigning user, and rejects any later change to a closed row. Both the assigning user and the releasing user are stored.

An employee may hold many assets. An asset may be unassigned.

## Recommendations

A recommendation is a draft until it is issued. Issuing freezes the form. Triggers reject updates and line changes after issue, and reject deleting an issued form. The PDF is generated with OpenPDF. Issuing a recommendation does not create an assignment.

## Personnel

The assign form reads employees from the RFID attendance Postgres (`GATE_ATTENDANCE_DB_*`). That pool is read-only: statements are selects, and the session is `default_transaction_read_only`. The rest of the application does not open that connection. Dashboard, assets, personnel already stored, and assignment history use this system's database.

Saving an assignment copies the employee number, name, position, email, and department into `personnel`, then stores the assignment against that local row. If the RFID database is down, the assign form and the assign request fail. History already recorded stays filled.

Employee ID is the match key when the same person is assigned again. Department names from the RFID record or a file create department rows when the name is new. An existing department with the same name is reused.

An optional HTTP directory sync remains for `APP_DIRECTORY_BASE_URL` and `APP_DIRECTORY_API_KEY`. A file import does not overwrite a directory row or a local row; those are reported as duplicates. A repeated import may refresh a previous import.

## Audit

Important operations, including sign-in, user administration, asset registration, retirement, assignment, transfer, release, recommendation issue, import, and directory sync, append a row to `audit_logs`. The API key is not stored.
