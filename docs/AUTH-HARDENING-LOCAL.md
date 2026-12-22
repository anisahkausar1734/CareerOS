# CareerOS authentication hardening — local milestone

Apply after Interview Prep. Adds verification, password reset/change, durable one-time code/rate controls, and session revocation. It does not enable public deployment, external email, university-ID verification, account deletion/export, or paid services. Existing private records are preserved.

## Windows
Stop both app servers with Ctrl+C (keep existing PowerShell windows).
```powershell
$patch = "$env:USERPROFILE\Downloads\CareerOS-AuthHardening-incremental.patch"
git apply --check $patch
# Only if check succeeds:
git apply $patch
```
Backend terminal:
```powershell
.\mvnw.cmd '-Dtest=AccountIsolationTests,LocalSkillGapServiceTests,LearningResourceServiceTest,LocalOpportunityServiceTest,JSearchJobProviderTest,PublicRepositoryEvidenceServiceTest,LocalCareerCopilotServiceTest,LocalInternshipAnalysisServiceTest' test
```
Frontend terminal:
```powershell
npm run build
node --test tests/*.test.js
npm run dev
```

## Temporary access to old fictional staging accounts
Strict default: unverified accounts cannot sign in. Existing records are not silently verified or modified. If you need access to old fictional accounts, run the following only in your local backend window:
```powershell
$env:CAREEROS_AUTH_ALLOW_UNVERIFIED_LOCAL = 'true'
# Optional only for an exact fictional testing address outside reserved example domains:
# $env:CAREEROS_AUTH_LOCAL_TEST_EMAILS = 'your-exact-fictional-address'
.\mvnw.cmd spring-boot:run
```
Test access works only on loopback and example.com/org/net, *.test, or an explicit private local allowlist. Never send or commit that list. Account Security shows the test exception and does not claim verification. Do not use real student accounts. Disable bypass for strict verification testing. Existing sessions must sign in again.

## Test full email flow with Mailpit (free synthetic mailbox)
1. Download the Windows binary from [official Mailpit installation](https://mailpit.axllent.org/docs/install/). Extract into a private folder. Open a fresh PowerShell there:
```powershell
.\mailpit.exe --listen 127.0.0.1:8025 --smtp 127.0.0.1:1025 --allowed-hosts 127.0.0.1,localhost
```
Use these explicit loopback binds; do NOT configure any SMTP relay/forwarding or public access. [Runtime options](https://mailpit.axllent.org/docs/configuration/runtime-options/) and [relay configuration](https://mailpit.axllent.org/docs/configuration/smtp-relay/).
2. In the existing backend PowerShell (fictional staging database only):
```powershell
$env:CAREEROS_AUTH_ALLOW_UNVERIFIED_LOCAL = 'false'
$env:CAREEROS_AUTH_MAILPIT_ENABLED = 'true'
.\mvnw.cmd spring-boot:run
```
3. In CareerOS create a fresh reserved fictional account (e.g. student-example@example.test). Login before verification must fail. The generic signup confirmation never exposes a code.
4. On your own machine open local mailbox http://127.0.0.1:8025. Copy the one-time verification code into CareerOS Verify Email. Choose a new password on that page; do not send the code or password in chat or logs. Sign in. Account Security displays Email verified. A successful confirmation revokes earlier sessions.
5. Requesting a code for an absent or already verified account has the same generic response as an eligible request. Request another verification code: the first is no longer valid. Verification expires after 30 minutes, and is one-time.
6. Use Forgot Password for the verified fictional account; copy reset code from Mailpit. Reset expires after 15 minutes and is one-time. Choose replacement password. Old password fails, other sessions lose access on next protected request.
7. Account Security > Change Password. Enter current password and choose a new one. Sign in again; another existing signed-in browser must be rejected on its next protected API request. Logout invalidates this session.
8. Stop Mailpit, clear synthetic messages, disable CAREEROS_AUTH_MAILPIT_ENABLED when finished. Never use actual student addresses or actual data in this local test.

## Design and remaining limits
- BCrypt cost 12; ≥12 characters, ≤72 UTF-8 bytes. Non-enumerating generic signup/request messages. Verify requires the token plus a newly chosen password; pre-registration by someone else cannot leave that person's password active. Reset only available for active verified accounts.
- 32 random bytes URL-safe, SHA-256 digest stored. Unique account/purpose record; new code invalidates old. Atomic find-and-remove before credential update, strict expiry even before TTL cleanup, purpose and persisted credential version binding. Password change/reset/verify atomically update hash and version. The auth guard rechecks active, verification/bypass and version for each protected API request. Old sessions invalidated; actual persistent session hosting is separate.
- Durable Mongo rate counters use hashed scope IDs, conditional increments and TTL. Login/signup 8/account,30/IP per 10min, verification/reset request 4/account,20/IP per hour each, token confirms 20/IP per 10min, password change 6/account,20/IP per 10min. Fail closed if limiter unavailable. Trusted proxy handling remains a production prerequisite.
- Only explicitly enabled loopback Mailpit is implemented, restricted to reserved synthetic addresses; remote provider disabled/not implemented, no actual delivery. Public message bodies are generic; a future external provider needs async dispatch/timing and privacy review.
- Unused legacy full-record UserProfile update gated to avoid overwriting concurrent credential versions. Active student profile unchanged. Account Security explains full account export/deletion/retention not yet implemented, and links to existing own-resume deletion. No automatic deletion/migration of real data.
- No public release gate removed. HTTPS secure-cookie packaging and persistent sessions, external email provider, actual Mongo TTL/index and atomic-operation smoke tests, privacy/deletion/export, backup/retention, dependency upgrades and historical secret cleanup remain production release blockers.

## Verification
Vite production build (2,310 modules) and 26 frontend Node tests passed. Backend tests use synthetic repositories/token/rate/credential doubles and test mail capture in memory. No external mail or live Atlas contacted. Full test excluding the Mongo-dependent context test is the targeted command above. Windows synthetic Mailpit and Atlas smoke testing remains.
