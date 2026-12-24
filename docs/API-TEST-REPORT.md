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

## Signup follow-up (24 Dec 2026)

The earlier report did not cover personal account signup: that feature did not exist in the original release. The new V2 Flyway migration creates a persistent viewer-account table with a unique normalized username, BCrypt hash and timestamp. Public signup requires 3–32 alphanumeric/underscore username characters and a 12–64 character printable ASCII password without spaces. The UI checks password confirmation. All public signup accounts have read-only viewer permission; HR is operator-configured only. No real payroll data or email address is collected.

| Suite | Result | Scope |
|---|---|---|
| Spring Boot JUnit integration regression | **34/34 PASS** | 29 original cases plus 5 signup-specific tests; 19 distinct REST contracts; actual BCrypt hashing checked, no failures/errors/skips. [JUnit evidence](signup-junit-results.csv) |
| Real PostgreSQL HTTP regression | **42/42 PASS** | Executable Spring Boot JAR, PostgreSQL 16.16, isolated schema `payroll_signup_test`, Flyway V1 and V2. All original 30 checks plus 12 signup/access checks. **19 distinct REST route contracts**. |
| Static UI entry and split-host build | PASS | Served HTML contains login and signup forms; JavaScript and generated Vercel config parse successfully. |
| Interactive signup UI | Not executed locally | Added browser test of account creation, confirmation mismatch, sign-in, dashboard, role indicator and sign-out. Local Chromium executable missing; live hosted browser click-through still needed. |

Initial signup-test execution caught a test expectation mismatch for the reserved two-character HR username (validation returns 400 before reserved username checking). A concurrent package build also invalidated test classpath scanning. Corrected the test expectation, ran the build/test separately and observed the final pass results above.

Observed API results: registration 201 with the username and VIEWER, correct new-account credentials 200, authenticated dashboard 200, duplicate case-insensitive username 409, invalid password/username 400, explicit HR role payload 400, new account's payroll write 403, wrong password 401, unauthenticated session and dashboard 401. Logout is client-side credential clearing for stateless Basic authentication, not server-token revocation; the HTTP checks simulate removal of credentials rather than a browser button click.

See [actual PostgreSQL signup HTTP evidence](signup-http-smoke-results.csv) for all response status codes, assertions and execution timestamps. Original reports remain historical evidence, not evidence that signup existed in the first release.

## Password minimum revision (24 Dec 2026)

At user request, minimum signup password length changed from 12 to **8 characters**. Maximum remains 64, printable ASCII only, no spaces. All role, reserved username and BCrypt protections remain unchanged. Both signup UI password fields use the same length constraints.

- **JUnit regression 35/35 PASS**: 29 payroll + 6 signup tests; the additional test confirms seven characters reject, eight create an account, and that account can log in as read-only. [JUnit evidence](min8-junit-results.csv)
- **Real PostgreSQL HTTP regression 45/45 PASS**: PostgreSQL 16.16, isolated disposable schema `payroll_min8_test`, same 19 distinct REST contracts. New boundary checks observed 400 for seven characters, 201 for eight, and authenticated read-only session 200 for the eight-character password. Previously tested role escalation and HR write protections passed again. [HTTP evidence](min8-http-smoke-results.csv)
- Vercel build and JavaScript syntax checks passed. Browser click-through should be verified against the redeployed site; no local browser pass claimed.

The 12-character minimum described in the previous signup report is historical, superseded by this revision.
