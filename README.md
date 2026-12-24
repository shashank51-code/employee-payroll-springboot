# LedgerPay | Employee Payroll Management System

An AI-assisted, interview-ready Java/Spring Boot portfolio implementation built with synthetic employee data. It demonstrates backend modeling, REST API design, compensation arithmetic, monthly payroll snapshots, reporting, validations, role gates and a responsive frontend. **It is a sandbox demonstration, not payroll/financial software and not intended to hold real employee information or execute payments.** Salary components are supplied as demo data; no statutory tax formulas are assumed.

## Try locally

- Java **21 full JDK**, Maven **3.9+**, PostgreSQL **16+**.
- Easiest PostgreSQL end-to-end setup: `docker compose up --build`, then open [localhost:8080](http://localhost:8080).
- Local development without a PostgreSQL installation: `mvn spring-boot:run -Dspring-boot.run.profiles=local` (H2 in memory, PostgreSQL compatibility mode; not a substitute for PostgreSQL tests).
- Seeded local accounts: `viewer / viewer-demo` (read only), `hr / hr-demo` (write). These are **local-only** sample credentials. The default production profile disables HR access unless `PAYROLL_HR_PASSWORD` is configured.
- Click **Create an account**, choose a unique demo-only username and password (12–64 non-space printable characters), verify via sign-in and use sign-out to clear browser credentials. Signup always grants read-only access. No email or real employee information is collected. Public demo accounts persist in PostgreSQL; no password recovery or production account verification is provided.
- With an existing PostgreSQL server, set `DATABASE_URL` (JDBC URL), `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `DATABASE_SCHEMA` (e.g. `payroll`), `PAYROLL_HR_PASSWORD` and run `mvn spring-boot:run`.
- A limited JRE-only sandbox with jdk.compiler but no ct.sym can use `mvn -Pjre-sandbox test`; use normal full-JDK Maven for ordinary development.

## Architecture and interview walkthrough

- **Presentation:** responsive HTML/CSS/vanilla JavaScript, native modal forms, semantic table UI, safe escaping of text, no stored session credentials. Uses REST endpoints over HTTP; no frontend mock of payroll results.
- **Controller:** JSON request/response edge; request DTOs with Jakarta Bean Validation; deliberate HTTP status codes 400 invalid, 401 unauthenticated, 403 forbidden, 404 missing, 409 duplicate/conflicting data.
- **Service:** transactions and business rules. Gross = basic + allowances. Net = gross - deductions. Use exact `BigDecimal` with scale two instead of floating-point arithmetic. Deny negative components or deductions above gross.
- **Repository:** Spring Data JPA/Hibernate reads and writes PostgreSQL tables. Flyway versioned schema. Departments own multiple employees; each employee can have multiple immutable payslip snapshots.
- **Integrity:** unique employee/month constraint, ordered pessimistic locking for payroll generation, optimistic version on employees. Duplicate runs skip existing payslips instead of generating duplicates. Historical salary and department names are copied to each payslip; editing current employee data does not rewrite history.
- **Security:** Spring Security role-based access (viewer GET API, HR read/write), BCrypt password hashing, signup with a fixed viewer role, reserved HR/viewer usernames, case-insensitive unique usernames and stateless HTTP Basic authentication (logout clears in-memory credentials; there is no server session/token to revoke), explicit allowed frontend origin when cross-origin. Production HTTPS is required. This demo is not hardened for actual HR data. It intentionally exposes *fictional* payroll values to read-only demo visitors.
- **Reports:** department counts and gross/deductions/net aggregation based on saved historical payslips, not current employee records.

## API catalogue

Authenticate using local viewer/HR credentials in the sandbox only, e.g. `curl -u viewer:viewer-demo http://localhost:8080/api/dashboard?month=2026-11`.

| Method | Path | Purpose |
|---|---|---|
| POST | /api/signup | Create read-only viewer demo account; returns 201 |
| GET | /api/session | Current role, write permission |
| GET | /api/departments | Directory |
| GET | /api/departments/{id} | Department details |
| POST | /api/departments | Create department (HR) |
| PUT | /api/departments/{id} | Edit department (HR) |
| GET | /api/employees | Filter by q, departmentId, active |
| GET | /api/employees/{id} | Employee profile |
| POST | /api/employees | Create employee (HR) |
| PUT | /api/employees/{id} | Update employee (HR) |
| PATCH | /api/employees/{id}/active | Enable/disable employee (HR) |
| GET | /api/employees/{id}/payslips | History, optional month |
| POST | /api/payroll/runs | Generate missing payslips (HR) |
| GET | /api/payroll/months | Generated months |
| GET | /api/payslips | Search/filter history |
| GET | /api/payslips/{id} | Payslip detail |
| GET | /api/reports/departments?month=YYYY-MM | Department aggregate report |
| GET | /api/reports/departments/{code}?month=YYYY-MM | One department's report |
| GET | /api/dashboard?month=YYYY-MM | Monthly overview and recent payslips |

Example: generate payroll for all active employees in local demo.

```bash
curl -u hr:hr-demo -H 'Content-Type: application/json' \
  -d '{"month":"2026-11"}' http://localhost:8080/api/payroll/runs
```

`POST /api/employees` example:

```json
{
  "employeeCode": "D-205",
  "fullName": "Fictional Person",
  "email": "sample@example.invalid",
  "jobTitle": "Software Engineer",
  "departmentId": 1,
  "basicPay": 40000.00,
  "allowances": 5500.00,
  "deductions": 2000.00,
  "active": true
}
```

Expected gross 45,500.00 and net 43,500.00. Department ID must already exist.

## Testing

`mvn test` executes server-side integration checks for 19 distinct REST routes and negative cases (unauthenticated/wrong credentials, viewer restriction, duplicate code/email, invalid month, missing ID, negative/fractional amounts, excessive deductions, empty period). See `docs/API-TEST-REPORT.md` and CSV execution evidence for observed results. A separate HTTP smoke runner is included in `scripts/http-smoke.py` for an isolated PostgreSQL-backed server. **It creates fictional records and must only run against a disposable database.**

## Render + PostgreSQL + Vercel (deployment instructions)

1. Create a Render Docker web service on the **free plan** and connect this repository. Build uses `Dockerfile`; health path `/actuator/health`; port is read from Render's `PORT`.
2. Link an existing authorized PostgreSQL database (Render may impose free-tier expiration). Sharing a single PostgreSQL instance between this app and another portfolio app is safe only with distinct schemas or separate databases. Use `DATABASE_SCHEMA=payroll` and a database role that may create that schema. Use a JDBC URL (e.g. `jdbc:postgresql://HOST:5432/DBNAME?sslmode=require` for external TLS), plus user and password from the provider, not a raw postgres:// URI. Keep DB credentials in Render's secret environment fields. Never commit them.
3. Set `PAYROLL_SEED=true` so only synthetic example data is present. Only enable HR writes with a strong private `PAYROLL_HR_PASSWORD`. Leave it unset/empty for a public read-only demo. Public `viewer-demo` is intentionally read-only synthetic access.
4. The Render HTTPS URL serves the UI and backend together. If a Vercel frontend is wanted, import this repo there and set `VERCEL_API_BASE` to that exact Render HTTPS origin. The build copies the static frontend to `dist/` and injects the non-secret API origin. Set `PAYROLL_ALLOWED_ORIGIN` in Render to the Vercel HTTPS origin (no trailing slash), then redeploy. Free plans can cold-start, expire or change; don't authorize payment cards or a paid plan merely to keep this demo alive.

## Project contribution

This new implementation was built with AI-assisted coding under the project owner's direction. Commit timestamps and messages reflect actual build milestones, not an invented earlier work history. Study the architecture and exercise the local HR flow before discussing the implementation in an interview. Existing resume projects should not be represented as this new implementation's earlier history.
