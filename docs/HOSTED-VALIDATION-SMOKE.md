# Temporary hosted validation smoke: operator runbook

**Scope:** isolated, time-boxed synthetic integration smoke and controlled real-inbox authentication test. This is not a production release and is not public enrollment. Do not change the current closed Render pilot, use real student records, enter a card, buy credits, or share secrets. No actual provider requests were made by the patch author. The existing local app and hosted-pilot profile still deny these capabilities by default.

## 1. Apply and verify offline

Exact predecessor: staging-test **2de7f0860b86889c3ebe61e6221e52bb95dcdf20**. The patch includes a single cohesive change, a private smoke console, exact provider fixtures, two temporary modes, ledger protections, and a Docker JAR resource guard. It does not enable the modes for you.

PowerShell, new terminal, backend stopped:

```powershell
cd "$HOME\CareerOS-staging"
git status --short
git rev-parse HEAD
$p = "$HOME\Downloads\CareerOS-HostedValidationModes-incremental.patch"
git apply --check $p
if ($LASTEXITCODE -ne 0) { throw "Stop: patch predecessor mismatch" }
git apply $p
git diff --check
cd backend
.\mvnw.cmd test "-Dtest=HostedValidationPolicyTest,HostedMailValidationWorkflowMvcTest,HostedIntegrationValidationMvcTest,HostedValidationLedgerTest,HostedPilotPolicyTest,MailValidationPolicyTest,MailValidationMethodGateTest,MailValidationWorkflowMvcTest,CentralAiProtocolTest,CentralAiServiceTest,CentralAiQuotaTest,GroqAiProviderTest,JSearchBudgetTest,AuthRateStoreReadinessTest"
cd ..\frontend
node --test (Get-ChildItem .\tests\*.test.js | ForEach-Object { $_.FullName })
npm.cmd run build
cd ..
```

Check the actual logs, not only the last line. The exact pristine predecessor reproduced one obsolete frontend assertion in approvedBrand.test.js (4/5). This patch includes a clearly separate test-only correction matching the approved Settings sidebar and legacy Account Security route; neither the Sidebar nor branding assets are modified. Actual paid/live providers are not part of unit tests. Run with test-only mocked or disposable data, never real student records. Full contextLoads requires a test MongoDB with normal index settings or an explicitly test-only index-disabled startup; neither substitutes for the later actual Atlas check.

Do not deploy until the tests and review are approved. Use a separate branch/service if desired; commit only reviewed source, never .env, logs, Maven caches, credentials or quota exports. Docker build checks that the packaged Spring Boot archive includes BOOT-INF/classes/interview-practice-bank.json before the runtime image is created.

## 2. Keep the existing pilot and accounts intact

Prefer one **separate Free Render web service** for temporary tests, not the existing CareerOS URL. Check actual workspace remaining pooled 750 Free instance hours, build minutes, outbound bandwidth and no payment/overage exposure before creating a service. Render's included quota is shared; if insufficient, stop. Auto-Deploy off, no keep-awake pings. Use exact reviewed commit and Docker runtime. A temporary existing-service switch is NOT the default: would need separately approved downtime, save/restore of exact settings and no live traffic, and must never accidentally run against the old database.

Render Free's disk is ephemeral; cookies are secure but sessions are in memory and do not survive restart/sleep. Data must be in isolated Atlas for this smoke. Free SMTP ports 25/465/587 are blocked; the existing Brevo transport uses fixed HTTPS REST on 443. Official references:
- https://render.com/docs/free
- https://render.com/docs/outbound-ip-addresses
- https://www.mongodb.com/docs/atlas/reference/free-shared-limitations/
- https://www.mongodb.com/docs/atlas/backup/cloud-backup/free-cluster-backup/ (paid preview; **do not activate**)

Create only dedicated database-specific Atlas credentials (readWrite on exactly the disposable database, not an admin or existing staging/pilot DB credential). Use actual service region's published Render outbound IP ranges, no 0.0.0.0/0; IP ranges are shared, not private. TLS SRV URI, bounded options:
```
mongodb+srv://<private credentials>@<Atlas host>/<dedicated database>?tls=true&timeoutMS=5000&serverSelectionTimeoutMS=5000&connectTimeoutMS=5000&socketTimeoutMS=5000&maxPoolSize=8&minPoolSize=0
```
Never paste the URI into chat, Git, command arguments/screenshots or build args. Use Render runtime secret environment settings. **Keep synthetic and real inbox databases separate**:
- integration: `careeros_hosted_synthetic_v_<id>` (suffix 3–10 lowercase ASCII letters/digits/underscore; e.g. `careeros_hosted_synthetic_v_smoke`, 33 bytes; full name at most 38 bytes). Pre-provision exactly one verified reserved fictional account, e.g. `pilot@example.test`. No other profiles/documents/records. Use the existing trusted local Mailpit verification procedure against this dedicated database with provider flags disabled; see HOSTED-PILOT-PREP.md. Stop it after provisioning. Do not bypass verification.
- mail: `careeros_mail_validation_hosted_<id>` (suffix 3–6 lowercase ASCII letters/digits/underscore; e.g. `careeros_mail_validation_hosted_smoke`, 37 bytes; full name at most 38 bytes), one real inbox controlled by the operator, prior separate mail credentials/key, no student records. Start empty except verified quota rows; use a fictional display name. Do not import users/profiles from existing databases.

Set normal index integrity and verify actual index definitions in the disposable database before any external request. Unique users.email, account_tokens.digest; TTL expiresAt 0 for account_tokens/auth_rate_windows; ordinary required indexes per production-readiness.md. For Groq also verify the **unique** compound career_ai_copilot_results (email, ownerAccountId, fingerprint), and auth_rate_windows.expiresAt TTL zero. No sparse/partial substitute. Use the app's read-only startup preflight optionally after all required indexes are prepared; it does not create missing indexes or prove production readiness.

## 3. Generate operator access privately

One selected provider per run; integration and mail are mutually exclusive. Expiry must be in the **current UTC hour** (end of that hour allowed), so don't start a deployment near the boundary. Provider dispatch reserves enough time to finish (>70 seconds before expiry). Reconfigure only after stopping/reconciling the previous run; no automatic renewal. Generate a fresh 256-bit token locally in PowerShell, do not choose a password or echo a token:

```powershell
$b = New-Object byte[] 32
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($b)
$access = -join ($b | ForEach-Object { $_.ToString('x2') })
$sha = [Security.Cryptography.SHA256]::Create()
$digest = -join ($sha.ComputeHash([Text.Encoding]::ASCII.GetBytes($access)) | ForEach-Object { $_.ToString('x2') })
$utc = [DateTimeOffset]::UtcNow
$expiry = [DateTimeOffset]::FromUnixTimeSeconds(([long]([Math]::Floor($utc.ToUnixTimeSeconds()/3600.0))*3600)+3600).ToString('o',[Globalization.CultureInfo]::InvariantCulture)
$digest  # only the non-secret digest, to configure server
$expiry
```

Use `Set-Clipboard $access` only when ready to enter the private console in your own browser; clear clipboard immediately afterward (`Set-Clipboard -Value ' '`). Do not send it anywhere else or reuse it. The server stores the digest; the console keeps the secret only in volatile browser memory and sends it in X-CareerOS-Validation-Access on same-origin requests. No URL, Vite variable, log, storage or automatic calls. Every action also uses the existing exact origin, CSRF token and (for providers) verified fictional account. A stolen header credential is replayable until expiry; keep it private, rotate if suspected, suspend the service. The high-entropy token prevents practical guessing; failed checks have a coarse rejection counter, not a full edge DoS control. This is not a public authentication service or a substitute for an approved private network.

## 4. Quota handover before enabling a provider

**Stop ALL local/other provider-enabled runtimes**, including any script or other service using the same provider account/project. Disable their keys/enable flags before handover; stop the temporary service during changes. Confirm owner authorization, actual provider free plan/no billing and correct quotas, account-level usage, operator-only key, no unknown in-flight request. For Groq wait at least 90 seconds and confirm no pending/block, preserve nextAllowedAt. Do not use actual provider usage to reduce independently charged app counters. These operator attestations cannot technically prove exclusivity: if another caller is possible, STOP. Never run two copies of a provider ledger at the same time. Use one provider-enabled runtime and one authoritative source ledger at a time.

We use a quiesced operator handover of **only quota rows**, not a new shared DB credential or student records. For Atlas Data Explorer / authorized mongosh use Extended JSON or exact BSON types (dates must remain BSON Date, counters BSON Int32/Int64). Read exact IDs in the authoritative source and note values privately. Copy only these rows to the dedicated target; verify individually after copy, before enabling. Do not dump/copy users, email tokens, profiles, resumes, private answers or any whole DB. Do not overwrite an existing unrelated ledger; if destination already contains a prior run, fully reconcile and compare values and windows first. A truly absent *current* day/hour/mail bucket may be explicitly seeded with count 0 only after independently confirming it did not exist in the authoritative source. Never reset an existing row, use a smaller floor, or delete a block/pending record to make a test work. The hosted code refuses missing/malformed/decreased/foreign-window rows and doesn't create missing shared counters, rollover, or unblock.

Set these per-run environment values; names are actual Spring env bindings:
- `CAREEROS_HOSTED_VALIDATION_LEDGER_DAY`: current UTC YYYY-MM-DD (not IST date).
- `CAREEROS_HOSTED_VALIDATION_LEDGER_MAX_ADDITIONAL_ATTEMPTS`: 1 for JSearch, 1 for Groq, 1–12 GitHub HTTP requests, 1–4 Brevo sends. Absolute existing caps also remain. Set the smallest approved useful amount.

### JSearch (selected provider jsearch)
Copy collection `jsearch_request_budget`: _id **billing-cycle** (start/end BSON dates, count, blocked boolean) and current UTC-date _id YYYY-MM-DD, count. Retain all authoritative previous day rows in source; if transferring a longer interval, preserve its full history. No blocked row or changed/expired billing anchor. If current day does not exist, explicitly confirm absence before seeding zero in source/target. Configure independent floors:
- `CAREEROS_HOSTED_VALIDATION_LEDGER_DAILY_COUNT`, `CAREEROS_HOSTED_VALIDATION_LEDGER_CYCLE_COUNT`: exact previously charged counts (not just observed provider usage).
- `JSEARCH_FREE_PLAN_CONFIRMED=true`, `JSEARCH_API_KEY` secret, `JSEARCH_BILLING_CYCLE_START` and `JSEARCH_BILLING_CYCLE_END` exact active UTC instants, `JSEARCH_BILLING_CYCLE_USED` verified portal count (no higher than authoritative copied ledger; if provider usage is higher, reconcile first). `JSEARCH_DAILY_CAP` and `JSEARCH_CYCLE_CAP`: absolute app limits no higher than verified remaining account allowance, at most 5/day and 180/cycle. Do not change an active anchor or lower prior charges. `JSEARCH_REVIEW_PROVIDER_DESCRIPTION=false`; no listing text sent to AI or retained in new storage.
The console authorizes a fixed Software Engineer / India search; choose Jobs OR Internships for one reservation, not both. JSearch API credit consumed only after explicit click & quota reservation. If no authorized attempts remain, leave off.

### GitHub (selected provider github)
Copy `github_evidence_request_budget` current UTC-hour row _id exact ISO e.g. YYYY-MM-DDTHH:00:00Z, count. Only seed zero after confirming current row absent. Set `CAREEROS_HOSTED_VALIDATION_LEDGER_HOUR`, `CAREEROS_HOSTED_VALIDATION_LEDGER_HOUR_COUNT`. No GitHub API key. Existing 12/hour total includes multiple bounded metadata/tree/manifest/archive requests; one review is not necessarily one HTTP call. Fixed public 2048 repository only; allow enough of the remaining cap for a review, no retries. Partial/unavailable is a valid smoke outcome.

### Groq (selected provider groq)
Copy exact `career_ai_quota` row _id **groq-copilot-v1**; preserve BSON revision, day/month, daily/monthlyRequests, daily/monthlyTokens, nextAllowedAt, spacingSeconds (90), possible blockedAt/pendingId/pendingAt. Do not proceed if pending/blocked, malformed, stale day/month, or any conflicting state. No automatic rollover in this hosted validation. If the existing ledger is from an older UTC day or month, STOP and plan a separately reviewed ledger transition; don't manually change the dates/counts or send an extra request just to initialize.
- `CAREEROS_HOSTED_VALIDATION_LEDGER_DAILY_REQUESTS`, `MONTHLY_REQUESTS`, `DAILY_TOKENS`, `MONTHLY_TOKENS`, `REVISION`, `NEXT_ALLOWED_AT` (each with full prefix): copied authoritative values. nextAllowedAt UTC ISO milliseconds. App reserves 7168 tokens per request even if billed usage lower; absolutely no refunds/reset.
- All previously verified local AI settings required: `CAREEROS_AI_ENABLED=true`, `CAREEROS_AI_FREE_ACCOUNT_VERIFIED=true`, `CAREEROS_AI_NO_BILLING_VERIFIED=true`, `CAREEROS_AI_ZDR_VERIFIED=true`, `CAREEROS_AI_TERMS_VERIFIED=true`, `CAREEROS_AI_DEDICATED_ORG_VERIFIED=true`, `CAREEROS_AI_WINDOW_SAFETY_VERIFIED=true`, `CAREEROS_AI_MODEL=openai/gpt-oss-20b`, `CAREEROS_AI_KEY` runtime secret, `CAREEROS_AI_VERIFIED_AT` exact current UTC ISO from `[DateTime]::UtcNow.ToString('o',[Globalization.CultureInfo]::InvariantCulture)`. No unblock-reviewed-at in this test.
- `CAREEROS_AI_VERIFIED_MINUTE_REQUEST_CAP`, `CAREEROS_AI_VERIFIED_MINUTE_TOKEN_CAP`, `CAREEROS_AI_VERIFIED_MINUTE_TOKEN_MODE` combined (or actual verified split plus separate caps): re-check current organization/project Free limits. `CAREEROS_AI_DAILY_REQUEST_CAP`, `CAREEROS_AI_MONTHLY_REQUEST_CAP`, `CAREEROS_AI_USER_DAILY_REQUEST_CAP`, `CAREEROS_AI_DAILY_TOKEN_CAP`, `CAREEROS_AI_MONTHLY_TOKEN_CAP`: existing absolute caps sufficient only for previously charged counts + at most one authorized reservation and safely below provider caps. `CAREEROS_AI_BASELINE_DAILY_REQUESTS`, `CAREEROS_AI_BASELINE_MONTHLY_REQUESTS`, `CAREEROS_AI_BASELINE_DAILY_TOKENS`, `CAREEROS_AI_BASELINE_MONTHLY_TOKENS`: actual provider/account reviewed usage, not exceeding copied app count; if provider is higher reconcile first. Never infer usage or decrease prior charged counters. Existing owner-specific daily request cap remains.
- Check provider docs and actual account settings: https://console.groq.com/docs/your-data ; https://console.groq.com/docs/rate-limits ; https://console.groq.com/docs/legal/services-agreement. Adult individual review, free account and Inference ZDR; no raw profile/history/documents, no company data, only exact fictional question. Consent preview must be reviewed again before any send. One saved result on success; read again without generation.

### Brevo (selected provider mail)
Copy only the 2 external global mail windows from `auth_rate_windows`, not per-user rate records. Daily bucket uses 86400 seconds, period fixed epoch-aligned 2592000 seconds (30 days, **not a calendar month**). ID is SHA-256 of UTF-8 key + "|" + epoch bucket start seconds + "|" + period length. Actual keys: mail-brevo-global-daily and mail-brevo-global-period. BSON expiresAt = bucket start + length + 3600 seconds. Counter ≤20/day and ≤200/period. Inspect exact current rows from the previous isolated local mail DB, preserve counts; explicit zero only confirmed absence. Compute non-secret row IDs privately:
```powershell
function Get-MailWindow([string]$Key,[long]$Length) {
    $epoch = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
    $start = [long]([Math]::Floor($epoch / [double]$Length) * $Length)
    $h = [Security.Cryptography.SHA256]::Create()
    $id = -join ($h.ComputeHash([Text.Encoding]::UTF8.GetBytes("$Key|$start|$Length")) | ForEach-Object { $_.ToString('x2') })
    [pscustomobject]@{ Id=$id; Start=[DateTimeOffset]::FromUnixTimeSeconds($start).ToString('o'); ExpiresAt=[DateTimeOffset]::FromUnixTimeSeconds($start+$Length+3600).ToString('o') }
}
Get-MailWindow 'mail-brevo-global-daily' 86400
Get-MailWindow 'mail-brevo-global-period' 2592000
```
Set `CAREEROS_HOSTED_VALIDATION_LEDGER_DAILY_COUNT`, `CAREEROS_HOSTED_VALIDATION_LEDGER_PERIOD_COUNT`, `CAREEROS_HOSTED_VALIDATION_LEDGER_PERIOD_START` from verified windows/values. Check actual Free remaining quota and no queued mail; Brevo free public docs 300/day, queues transactional overflow: https://help.brevo.com/hc/en-us/articles/208580669-FAQs-What-are-the-limits-of-the-Free-plan. App is stricter. No auto retry. Only verified sender and single approved inbox. Two normal deliveries (verify + reset), maximum four attempts for the entire smoke, stop if not received.

## 5. Temporary Render runtime environment (one provider per run)

Common to both modes (besides dedicated URI and secret digest):
```
SPRING_PROFILES_ACTIVE=hosted-pilot,hosted-integration-validation   # OR hosted-pilot,hosted-mail-validation
CAREEROS_RELEASE_MODE=hosted-integration-validation                # OR hosted-mail-validation
CAREEROS_HOSTED_SYNTHETIC_ACK=true                                  # required for synthetic integration
CAREEROS_HOSTED_PILOT_ORIGIN=https://<exact-temporary-service>.onrender.com
CAREEROS_HOSTED_PILOT_EMAILS=<one exact reserved fictional email OR one approved real inbox in mail mode>
CAREEROS_HOSTED_VALIDATION_MODE=integration                         # OR mail
CAREEROS_HOSTED_VALIDATION_PROVIDER=jsearch                        # OR github / groq / mail
CAREEROS_HOSTED_VALIDATION_OPERATOR_ACK=true
CAREEROS_HOSTED_VALIDATION_EXCLUSIVE_RUNTIME_ACK=true
CAREEROS_HOSTED_VALIDATION_LEDGER_HANDOVER_ACK=true
CAREEROS_HOSTED_VALIDATION_ACCESS_SHA256=<digest only>
CAREEROS_HOSTED_VALIDATION_EXPIRES_AT=<this UTC hour end>
CAREEROS_OPS_ADMISSION_ENABLED=true
CAREEROS_OPS_MAX_INFLIGHT=4
CAREEROS_OPS_NEW_CSRF_SESSIONS_PER_MINUTE=20
CAREEROS_AUTH_ALLOW_UNVERIFIED_LOCAL=false
CAREEROS_AUTH_MAILPIT_ENABLED=false
CAREEROS_PRIVACY_SINGLE_INSTANCE_ERASE=false
CAREEROS_AI_ENABLED=false                                           # true ONLY for selected groq with verified settings
CAREEROS_MAIL_VALIDATION_ENABLED=false                              # true ONLY in selected mail
```
Render sets RENDER_EXTERNAL_URL itself; exact match is enforced, no fabricated alternate host and no forwarded-header trust. Application-hosted-pilot.yml configures 0.0.0.0 bind/PORT, secure cookies, same-origin and dedicated URI. The original hosted-pilot profile alone remains unchanged; never configure new mode on it unintentionally. Do not enable a production/public/real-student profile.

For the mail-only mode also:
```
CAREEROS_MAIL_VALIDATION_CONTROLLED_RECIPIENT_ACK=true
CAREEROS_MAIL_VALIDATION_VERIFIED_SENDER_ACK=true
CAREEROS_MAIL_VALIDATION_FREE_PLAN_ACK=true
CAREEROS_MAIL_VALIDATION_PRIVACY_SETTINGS_ACK=true
CAREEROS_MAIL_VALIDATION_SENDER=<verified sender>
CAREEROS_MAIL_VALIDATION_RECIPIENTS=<same single exact approved inbox>
CAREEROS_MAIL_VALIDATION_API_KEY=<restricted transactional key>
```
For integration leave mail flag and key absent/off. Disable/remove all unused provider keys, especially JSearch confirmed flag in other modes, Groq enabled flag in others. No provider URL overrides, no public open registration, no local bypass, no production profile. The old closed pilot is not the temporary service. Setting provider credentials on the old pilot will not expose these APIs.

## 6. First controlled smoke and stop conditions

With approved configuration and the operator present, manual deploy exact reviewed commit to temporary service. Check build and startup, /healthz and /readyz separately (not proof of provider calls or index state). Open `https://<temporary-service>.onrender.com/hosted-validation`. It is intentionally a private operator smoke console, not a full ordinary student dashboard. Static page can be retrieved but no capability/account data or action without valid header access. No navigation/startup call to a provider. Paste the private access token in your own browser only. The server returns selected mode/provider/account and expiry. If wrong/expired/mixed mode, account or unavailable, stop; no repeated secret guessing. Confirm the existing closed pilot is unchanged.

Integration: sign in the one verified fictional account, select exactly current provider section. Test one operator-authorized action:
- GitHub 2048 fixed repo evidence; observe regular/eligible/inspected counts and explicit partial/unknown; no execute or applicant records.
- JSearch one generic search jobs OR internships; actual response count, cache status; check charged provider count and local ledger exactly once, no auto retries.
- Groq availability status, exact Preview (read both messages; no profile/history), explicit adult confirmation & consent, Generate once. Verify result state and saved response reopen. Refresh requires re-entering operator access; account session may survive ordinary reload, sign in again after restart; saved responses should be owner-specific and re-open without generation. Do not claim answer quality or Free hosting readiness on a single result.

Mail only: no public auth actions; approved operator enters token first. Enter fictional-name test account password and create, check **actual email receipt** at controlled inbox, verify using code and a chosen password; sign in and see verified. Request password reset once; check actual delivery, use the code, verify old password fails and new one works. No student profile, Resume, JSearch, GitHub, Groq, notifications, help or arbitrary recipient use. Keep code/private credentials off screenshots/chat. Signup and resend requests are deliberately generic; delivery is not proven by success UI until the approved inbox receives the mail.

Observe counters/ledger and provider dashboard before/after each authorized attempt; if 4xx/429, timeout/unknown, mismatch, no actual email receipt, or partial evidence, STOP rather than retry or raise cap. Current code supports scope, not automatic proof of delivery, exclusive cross-runtime deployment, billing guarantees, employer accuracy, production student readiness or persistence of login sessions.

## 7. Reconcile before local resume; cleanup only after separate approval

1. Suspend temporary service (stop all requests), remove provider keys/disable selected provider, ensure no active caller. Wait for pending network operation to settle **without retry**. Keep original local provider disabled. Re-read actual provider dashboard and exact target/source ledger.
2. Retain exact target values, blocks, pending and cooldown/revision. Migrate ONLY quota rows back to the original authoritative ledger with the same IDs/anchor/date, preserving or increasing ALL charged counters; use exact typed BSON and compare-before-write with the source values recorded at handover. Do not replace whole collections. If source changed while supposedly stopped, unknown state, conflicting dates/anchor, pending, decreasing value or invalid BSON, stop and investigate; no automated merge/reset. Preserve evidence of unknown blocks. Groq whole quota row must be preserved, including pending/block/nextAllowedAt; do not derive lower counters from provider usage. For day/hour/mail rows expired naturally, do not create fresh counters or discard active-period charges; reconcile while still in same window where practical, retain records and use separately reviewed transition if it has rolled. Never restore stale backup over current counters. Verify merged source rows before enabling local again.
3. Delete/revoke temporary provider key and Atlas database-specific credential as appropriate after authorized test; clear access secret, clipboard, test password and browser content, suspend service. No background automation/pings. Only after explicit authorization and verified reverse handover, arrange deletion of temporary synthetic test-data DB and distinct real-inbox DB according to agreed retention. No destructive command included; never erase the original pilot/staging/production or shared provider ledgers. Brevo may retain delivery metadata under its settings; no promise of immediate deletion.
4. Check storage/retention/backup/restore independently. Atlas managed backup preview can cost money; do not enable. Manual encrypted, access-controlled, quiesced mongodump/mongorestore matching version restore drill can be separately approved; restored sessions/tokens/credentials and quota/erasure ledgers need review. No real-student PII or released data in this smoke. Actual persistent sessions, complete data lifecycle, email domain/sender controls, multi-account load, quotas under concurrency, provider terms and privacy release approval remain separate gates.

Do not claim production readiness. Hosted mode expiry and capability/fixture checks are fail closed, but operator attestation is not an external distributed lease and a test service is still publicly reachable. Keep it dedicated, temporary, and suspended outside authorized tests.
