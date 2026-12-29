# LPU Asset Inventory

Institutional inventory for computers, peripherals, and other physical assets. The deployment stack matches the campus systems: a Spring Boot WAR on Tomcat 11, PostgreSQL 17, an Angular dashboard, and Nginx.

## Run

```powershell
copy .env.example .env
docker compose up --build
```

Open http://localhost or https://localhost . The first administrator is `admin` / `ChangeMe123!` unless `.env` sets different values. Change that password from the header after signing in. The first start writes a self-signed certificate under `data/web/certs/` when that folder has none. Replace `fullchain.pem` and `privkey.pem` with the real certificate for production.

Postgres is published only on this machine, on host port 5436, so it does not collide with another campus Postgres on 5432. Tomcat is on `127.0.0.1:8086`. The Angular dev server is on `127.0.0.1:4206`. Nginx publishes the site on ports 80 and 443.

Set `FRONTEND_MODE=production` to serve the built dashboard instead of `ng serve`.

## Context path

`/asset-inventory`

Login: `POST /asset-inventory/api/auth/login`

## Personnel directory

Assignment reads employees from the RFID attendance Postgres at `GATE_ATTENDANCE_DB_HOST` (campus default `10.1.10.16`). The connection is read-only. A copy of the employee is stored here when the assignment is saved, so assets, personnel already on file, and assignment history stay available when that database is down. Only assigning needs it. CSV or Excel import remains available for local records.

Import columns: `employeeNo`, `name`, and optionally `department`, `position`, `email`.

## Phase 1 boundaries

The system registers individual assets, assigns one active accountability at a time, keeps assignment history, issues recommendation PDFs, and writes an audit log. It does not include QR scanning, procurement, maintenance, depreciation, disposal approval, or email notifications.

See `docs/phase-1.md` for the data rules.

## Tests

From the Maven module, `mvn test` runs the unit tests and `InventoryApiIT`. That integration test uses Testcontainers when the Java Docker client can reach the engine. Otherwise start PostgreSQL 17 and set `IT_JDBC_URL`, `IT_JDBC_USER`, and `IT_JDBC_PASSWORD` before `mvn test`.

In `frontend`, `npm test` and `npm run build` cover the Angular app. Node 24 is the version used by the Compose dev container.
