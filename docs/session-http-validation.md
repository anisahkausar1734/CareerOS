# CareerOS actual HTTP session-validation harness

This is a **synthetic local-only integration test**, not a real student deployment. It never accepts an externally supplied URI, account, credential, host, URL, cloud profile or server address. It creates an isolated temporary data directory, starts a personal local MongoDB server on a random non-default loopback port, starts two separate JVMs that share only that disposable Mongo server, and destroys the test processes and temporary directory afterward. All passwords and the database suffix are generated at runtime; no tokens, passwords, response content, cookies, provider key material, or child logs are printed.

Prerequisites: Python 3 (standard library only), a local Java executable, a supported local MongoDB server executable, and a **trusted locally-built CareerOS backend jar made with the session-validation Maven profile**. No cloud DB or hosted account is involved. Install or obtain MongoDB only through an official free Community source supported for your OS. The script does not download anything. Ensure enough free RAM and disk for two JVMs and a local MongoDB instance.

From the applicable checkout, build in a fresh terminal without live credentials:

```powershell
cd backend
.\mvnw.cmd clean '-Psession-validation' '-DskipTests' package
cd ..
```

Then run the local harness:

```powershell
python .\scripts\session_http_validation.py --jar .\backend\target\careeros-backend-session-validation.jar --mongod "C:\Program Files\MongoDB\Server\<version>\bin\mongod.exe"
```

On a Linux machine, use `python3` and the absolute local MongoDB executable path, optionally `--java <java executable>`. The harness overrides environment configuration, starts the seed fixture only for instance 1 and waits for its fixed ready marker, and suppresses raw service logs. A missing executable, fixture timeout, failed check, unknown response, or unavailable database response is a nonzero failure, not a pass. During the idle check expect a deliberate ~48-second wait; do not interact with the generated localhost app.

Actual HTTP coverage upon a successful run:

- Guest access denied; no login without CSRF.
- Verified synthetic login rotates the anonymous session; cookie has HttpOnly, SameSite=Lax, host-only and Path=/; no persistent lifetime and no Secure flag for **this HTTP loopback test**. Hosted HTTPS Secure behavior remains a different security configuration/test.
- Former session cookie and pre-login CSRF are unusable; current CSRF accepted across instances.
- Accounts A and B read only their own seeded profile; protected feature gates reject signup, verification, reset, profile writes, privacy export, PDF download, portfolio and opportunity context.
- One cookie is accepted on both separate Java instances; keeps working after stopping and starting the first process. Log out B using the other instance, replay across both and confirm A remains signed in.
- Independent A sessions are both rejected after a real password-change endpoint call, old password is rejected, new password works; idle expiry is checked after 45 seconds.
- Stop the owned disposable Mongo process; a protected identity request must return an actual HTTP denial/server error and not previously cached identity. A timeout alone fails the check.
- No actual eight-hour wall-clock wait: absolute expiry must be verified separately by unit/codec coverage; no clock-mutation endpoint or production database edits.
- Optional `--mongodump` and `--mongorestore` (both required together): test a quiesced local BSON archive, SHA-256, scoped restore to a new disposable namespace, restored credentials/profiles and account isolation. Live sessions, auth tokens and auth rate windows are deliberately excluded; an active source cookie must not regain access on restore. The archive is temporary and is deleted along with the fixture. This does not verify encrypted backups, actual Atlas backups, retention or production recovery. The harness is not load testing, browser/TLS testing, or proof of production infrastructure. Passing it is one engineering readiness milestone, not consent to public release.

Safety boundary: the script does not run external requests or configure Atlas/Render/email. It launches only the explicitly supplied local executables and the built app. The fixture must independently refuse all other profiles, databases, recipients, and unreleased routes. Stop on any nonzero result; investigate the latest safe check label locally without sharing credentials.

For the optional backup drill append `--mongodump <absolute-local-mongodump-path> --mongorestore <absolute-local-mongorestore-path>`. Use official MongoDB Database Tools and verify downloads before running. Do not reuse the generated jar for hosting or production. Return to the normal build with `cd backend; .\mvnw.cmd clean package` (with the ordinary synthetic test configuration).
