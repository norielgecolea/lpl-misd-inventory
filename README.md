# LPU IT Inventory

Institutional inventory for campus IT hardware: computers, peripherals, printers, network gear, servers, mobile devices, AV, UPS, and related equipment. The deployment stack matches the campus systems: a Spring Boot WAR on Tomcat 11, PostgreSQL 17, an Angular dashboard, and Nginx.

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

## Inventory scope

The system registers institutional IT hardware, records location and warranty, assigns one active accountability at a time from the RFID employee directory, keeps assignment and lifecycle history, tracks maintenance and disposal approval, and raises in-app notifications before end of life and warranty expiry. Asset tags print as Code 128 barcodes. A USB barcode scanner or the camera can open an asset by tag or serial number. It does not include software licenses, full procurement, depreciation, or email notifications.

See `docs/phase-1.md` for the original data rules. New schema changes live in later Flyway versions.

## Tests

From the Maven module, `mvn test` runs the unit tests and `InventoryApiIT`. That integration test uses Testcontainers when the Java Docker client can reach the engine. Otherwise start PostgreSQL 17 and set `IT_JDBC_URL`, `IT_JDBC_USER`, and `IT_JDBC_PASSWORD` before `mvn test`.

In `frontend`, `npm test` and `npm run build` cover the Angular app. Node 24 is the version used by the Compose dev container.
