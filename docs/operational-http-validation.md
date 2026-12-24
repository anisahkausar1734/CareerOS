# Tiny synthetic operational HTTP smoke

This is a **disposable, loopback-only** validation, not a load test of Render or Atlas and not a benchmark or indication of production capacity. It never connects to an already-running user app, accepts no remote server/port/URI or user account input, and uses only two reserved fictional fixture addresses and generated passwords. Run with a trusted locally-built session-validation artifact and verified local MongoDB Community executable. Use the ordinary Python 3 standard library; it does not download or install anything.

## Run locally

From the applicable checkout, without real DB or provider credentials:

```powershell
cd backend
.\mvnw.cmd clean '-Psession-validation' '-DskipTests' package
cd ..
python .\scripts\operational_http_validation.py --jar .\backend\target\careeros-backend-session-validation.jar --mongod "C:\Program Files\MongoDB\Server\<version>\bin\mongod.exe"
```

On Linux use `python3` and the official local Mongo binary path. An alternate local Java executable can be supplied as `--java`. The fixture process independently validates its build/profile, two reserved accounts, disabled outbound providers, and matching disposable DB path. Do not use this build for hosting.

If Mongo or Java cannot start, the smoke fails. There is no fallback to Atlas, a hosted app, mock database, personal credentials or actual student records. Restore the normal build after testing with the normal Maven profile.

To test the harness itself (not the backend) using only a standard-library synthetic HTTP server:

```powershell
python .\scripts\test_operational_http_validation.py
```

## What a successful run proves
- Actual locally built fixture JVM and disposable local database start. `/healthz` responds `200 ok` with no-store; `/readyz` responds `200 ready` with no-store after its bounded initial probe. Before dependency readiness, 503 may occur; this is expected.
- Anonymous identity denied, both verified fictional logins work with rotated HttpOnly session cookies, own profile works, cross-account profile returns denial, no private credentials/cookie/account-owner fields are reflected.
- Fixed **14 read requests** across two tiny waves at each of 1, 2 and 4 workers. No user-controlled concurrency, infinite retry or keepalive. Each successful response matches the fictional cookie owner; observed admission 503 must be generic `unavailable`, no-store, `Retry-After: 1`. The default limit is above four workers, so no 503 is expected; the harness labels that saturation was not exercised. All-503 waves fail.
- Privacy export remains closed in the session-validation artifact.
- Only the disposable Mongo process is stopped. Liveness remains 200; cached readiness expires to 503 unavailable within the bounded check, and an existing fixture session must not receive an authenticated identity while DB is unavailable.
- Output is limited to labels/statuses, counts and milliseconds; no passwords, raw response content, CSRF tokens, cookies, raw server logs or real accounts. Owned processes and temporary directory are cleaned up.

## Evidence and limits

The printed local JVM fixture boot duration is **not** a hosted cold-start measurement. Per-width p50 and nearest-rank p95 are computed from very small successful-response samples; 503 counts are reported separately. These figures cannot establish capacity, uptime, SLA, production throughput, memory usage, Atlas throttling, network/TLS behavior, actual browser UX, or complete DoS resilience. Admission overload/CSRF/session cap behavior should be verified by targeted backend tests rather than trying to saturate a host. The test does not submit emails, jobs or GitHub provider requests. The existing `session_http_validation.py` covers real local multi-JVM session durability, revocation and optional disposable backup/restore; neither harness proves a live Atlas recovery or real student deployment readiness.
