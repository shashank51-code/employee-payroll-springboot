# LedgerPay — hosted Render QA verification

**Execution:** 24 December 2026, 20:15–20:17 IST.  
**Deployment:** https://ledgerpay-payroll.onrender.com/  
**Tested build:** `b664edd` (Java 21, Spring Boot 3.5.7, actual PostgreSQL 16.16, Flyway payroll schema, Docker/Render Free).

All data was synthetic. No public HR write credentials or actual payroll data.

## Results

**HTTP checks: 16/16 passed**. The test run occurred at 14:46:30–14:47:17 UTC.

| Check | Method and route | Expected | Actual | Outcome |
|---|---|---:|---:|---|
| Health UP | GET `/actuator/health` | 200 | 200 | PASS |
| Viewer session (canWrite=false) | GET `/api/session` | 200 | 200 | PASS |
| Four departments | GET `/api/departments` | 200 | 200 | PASS |
| Six employees | GET `/api/employees` | 200 | 200 | PASS |
| Search Employee C (one record) | GET `/api/employees?q=Sample%20Employee%20C` | 200 | 200 | PASS |
| Department details | GET `/api/departments/1` | 200 | 200 | PASS |
| Employee detail | GET `/api/employees/1` | 200 | 200 | PASS |
| Employee payslip history | GET `/api/employees/1/payslips` | 200 | 200 | PASS |
| Payroll months | GET `/api/payroll/months` | 200 | 200 | PASS |
| December payslips (six records) | GET `/api/payslips?month=2026-12` | 200 | 200 | PASS |
| Payslip detail | GET `/api/payslips/13` | 200 | 200 | PASS |
| Department reports (four records) | GET `/api/reports/departments?month=2026-12` | 200 | 200 | PASS |
| Engineering report | GET `/api/reports/departments/ENG?month=2026-12` | 200 | 200 | PASS |
| Dashboard | GET `/api/dashboard?month=2026-12` | 200 | 200 | PASS |
| Unauthenticated request | GET `/api/employees` | 401 | 401 | PASS |
| Viewer cannot generate payroll | POST `/api/payroll/runs` (invalid month; no data mutation) | 403 | 403 | PASS |

## Browser checks (desktop Chrome, hosted application)

- Login via Explore read-only demo: PASS.
- Dashboard loaded with six active employees, six payslips, four departments: PASS.
- Employee search returned one match, and detail dialog opened: PASS.
- Read-only viewer cannot click Generate payroll: PASS.
- Sample payslip opens with synthetic-data disclaimer and amounts: PASS.
- Department reports loaded four entries: PASS.

## Deployment evidence and limitations

Initial build hit a Maven Central HTTP 429. A documented Google Cloud-hosted Maven Central mirror resolved the dependency download failure. Render completed the container build, Hikari connected to PostgreSQL 16.16, Flyway applied version 1 in the `payroll` schema, Spring Boot started, and both public endpoint and browser checks passed.

The full write/negative suite ran previously against disposable local PostgreSQL (30/30 HTTP checks, 18 distinct REST routes) and 29/29 local Spring integration checks; see [API test report](API-TEST-REPORT.md). Public hosting intentionally enables only read-only viewer access. Hosted write operations, mobile browser, load, penetration and tax compliance testing are not asserted. Render free web services can sleep and take time to wake; the free demo database expires January 23, 2027 unless migrated or upgraded. No paid plan was enabled.

## December 24, 2026 — signup release retest

Render showed deployment d6a0b25 succeeded. Live desktop UI retest verified the signup form's eight-character minimum and rejection of an under-minimum entry; an exactly eight-character synthetic password created a new account successfully. Sign-in opened the read-only viewer dashboard with six fictional employees; sign-out returned to login. The preceding signup release also rejected mismatched confirmation and duplicate username. Latest local real-PostgreSQL suite: 45/45 HTTP checks across 19 REST contracts (including seven characters rejected and eight accepted), 35/35 Spring tests. These results are not a full hosted regression; production password recovery, email verification and rate limiting are outside this demo.
