# LedgerPay API test execution report

**Execution:** 24 Dec 2026, IST (the HTTP CSV includes exact UTC timestamp).  
**Scope:** Service REST contracts, pay calculation integrity, roles, UI entry, schema isolation. All records were synthetic. No real employee or customer data were used.

## Actual results

| Suite | Environment | Passed / executed | Notes |
|---|---|---:|---|
| Spring Boot JUnit / MockMvc integration | Java 21, Spring Boot 3.5.7, H2 PostgreSQL-compatible local profile, Flyway V1, security filters | **29 / 29** | 18 distinct endpoint cases, 11 extended auth/validation/health cases; no failures, no errors, no skipped tests |
| Live HTTP smoke | Java 21 executable Spring Boot JAR, actual PostgreSQL 16.16, isolated `payroll_test` schema (Flyway created & migrated it), loopback server | **30 / 30** | 18 distinct REST endpoints, 10 edge cases, UI HTML and health checks; every assertion passed |
| Frontend JS syntax + Vercel build | Node.js `--check`, generated output with dummy HTTPS origin | **PASS** | No parse errors in app, runner, or final generated config |
| Interactive browser smoke | Local Chromium unavailable; attempted official Playwright headless install but download failed | **Not executed (environment blocked)** | Dedicated local-browser test runner included; verify UI interactions on actual deployment |
| Hosted Render / Vercel | External deployment | Not covered by these local executions | Verify live URL, TLS, upstream DB and Vercel origin after deployment |

Raw execution details in [HTTP evidence CSV](http-smoke-results.csv) (method/path, expected status + assertion, observed response excerpt/status, result and timestamp) and [JUnit evidence CSV](junit-results.csv) (individual test names, outcomes, runtime). No count is inflated by representing repeated requests as new APIs: 18 method + path contracts are individually covered. Extra requests and edge scenarios are identified separately.

### Selected verified business outcomes

- Basic = 12,000.25, allowance = 500.25, deduction = 250.50 → gross **12,500.50**, net **12,250.00**; observed through HTTP.
- Repeating monthly generation skipped the existing payslip (0 generated, 1 already generated); employee/month uniqueness constraint protects stored records.
- Updating employee basic pay to 20,000.00 and changing the name did not rewrite the prior payslip snapshot; verified via existing payslip endpoint.
- Inactive employee was excluded from a subsequent month; 0 eligible.
- Unauthenticated request received 401; read-only viewer trying payroll generation received 403.
- Duplicate department code received 409; negative amount, deduction exceeding gross and invalid month each received 400; missing payslip received 404.
- Department and dashboard figures were verified against saved snapshots; employee history/payslip search/month listing returned the generated records.

### Notes and limits

An initial local test execution failed because Mockito's inline agent could not attach in the restricted JRE sandbox (environment issue, not an API assertion). Removed unused Mockito test dependencies; subsequent integration suite passed **29/29** on the final source. A normal JDK uses standard javac `--release 21`; sandbox compilation required the included `jre-sandbox` profile because the runtime lacked the JDK symbol archive.

The seeded PostgreSQL application also started successfully and exposed the public UI and health endpoint; the dedicated interactive browser run could not launch because the sandbox Chromium executable target was missing. Do not count an unexecuted browser test as a pass.

The project is a demo; statutory payroll calculations, payment disbursement, real HR data security/compliance, load testing, penetration testing and production SLAs are explicitly out of scope. No live hosting or account setup is asserted by these tests.

## Reproduce

Use the local H2 test profile:

```sh
mvn test
```

On a full Java 21 JDK, build the normal executable JAR:

```sh
mvn package
```

Start the application against a **new disposable** PostgreSQL schema with `PAYROLL_SEED=false` and local HR password `hr-demo`. The smoke script creates synthetic fixtures, so do not run it against a real or shared user-facing database:

```sh
python scripts/http-smoke.py --allow-write-demo --base http://127.0.0.1:8080 --report docs/http-smoke-results.csv
```
